package com.example.car

import android.app.Presentation
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.example.data.maps.ROUTE_ONLY_STYLE
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.core.cockpit.CarProjectionSnapshot
import com.example.core.performance.DisplayPerformancePolicy
import com.example.core.performance.ThermalRecoveryGuard
import com.example.core.performance.MemoryPressureGuard
import com.example.core.performance.readDeviceWorkload
import com.example.data.maps.PreparedRoute
import com.example.data.maps.RouteMatcher
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import com.example.ui.components.installDirectionalMarker
import com.example.data.maps.MapOfflineRecoveryPolicy
import com.example.data.maps.hasValidatedInternet
import com.example.ui.components.MapDiagnosticEvent
import com.example.ui.components.MapDiagnosticKind
import com.example.ui.components.MapRenderDiagnostics
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Host surface lifecycle is independent of phone state. No location synthesis or readback. */
internal class HostMapRenderer(private val context: CarContext, lifecycle: Lifecycle) :
    DefaultLifecycleObserver {
    private var surface: Surface? = null
    private var display: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var view: MapView? = null
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var latest: CarProjectionSnapshot? = null
    private var previousRoute: List<Pair<Double, Double>>? = null
    private var previousProgress: Double? = null
    private var preparedRoute: PreparedRoute? = null
    private val thermalRecovery = ThermalRecoveryGuard()
    private val memoryRecovery = MemoryPressureGuard()
    private val initialDevice = readDeviceWorkload(context)
    private var previousPosition: Pair<Double, Double>? = null
    private var previousBearing: Int? = null
    private var centered = false
    private var following = true
    private var generation = 0L
    private var width = 0
    private var height = 0
    private var dpi = 0
    private val viewport = HostViewportPolicy()
    private val registration = HostSurfaceRegistration()
    private var lastBudgetCheck = -1L
    private var appliedFps = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private var styleTimeout: Runnable? = null
    private var styleFallback = false
    private var markerReady = false
    private var recovery = MapOfflineRecoveryPolicy()
    private var lastNetworkCheck = -1L
    private var lastCameraBearing: Double? = null
    private val cameraPacing = com.example.ui.components.CameraPacingPolicy()
    private val cadence = com.example.ui.components.MapFrameCadence()
    private val frameListener = MapView.OnDidFinishRenderingFrameListener { _, _, _ ->
        cadence.record(android.os.SystemClock.elapsedRealtimeNanos())?.let {
            com.example.ui.components.MapRenderDiagnostics.recordCadence(com.example.ui.components.MapDiagnosticKind.HOST, it)
        }
    }
    init { lifecycle.addObserver(this) }

    override fun onStart(owner: LifecycleOwner) {
        registration.start()
        registerSurface()
    }
    private fun registerSurface() {
        val ticket = registration.begin(android.os.SystemClock.elapsedRealtime()) ?: return
        // Use a distinct callback for every registration. The car app library
        // delivers these UI callbacks on the main thread, but a remote host may
        // already have queued events when its listener is replaced.
        val callback = object : SurfaceCallback {
            override fun onSurfaceAvailable(container: SurfaceContainer) {
                if (registration.accepts(ticket)) this@HostMapRenderer.onSurfaceAvailable(container)
                else discardSurface(container.surface)
            }
            override fun onSurfaceDestroyed(container: SurfaceContainer) {
                if (registration.accepts(ticket)) this@HostMapRenderer.onSurfaceDestroyed(container)
            }
            override fun onVisibleAreaChanged(visibleArea: Rect) {
                if (registration.accepts(ticket)) this@HostMapRenderer.onVisibleAreaChanged(visibleArea)
            }
            override fun onStableAreaChanged(stableArea: Rect) {
                if (registration.accepts(ticket)) this@HostMapRenderer.onStableAreaChanged(stableArea)
            }
            override fun onScroll(distanceX: Float, distanceY: Float) {
                if (registration.accepts(ticket)) this@HostMapRenderer.onScroll(distanceX, distanceY)
            }
            override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
                if (registration.accepts(ticket)) this@HostMapRenderer.onScale(focusX, focusY, scaleFactor)
            }
        }
        runCatching { context.getCarService(AppManager::class.java).setSurfaceCallback(callback) }
            .onFailure {
                if (registration.accepts(ticket)) {
                    registration.failed(ticket)
                    release()
                }
            }
    }
    override fun onStop(owner: LifecycleOwner) {
        // Invalidate the ticket before contacting the remote host.
        if (registration.stop()) runCatching { context.getCarService(AppManager::class.java).setSurfaceCallback(null) }
        latest = null
        release()
    }
    override fun onDestroy(owner: LifecycleOwner) {
        onStop(owner)
        owner.lifecycle.removeObserver(this)
    }
    private fun discardSurface(supplied: Surface?) {
        // A stale or malformed event must not release the currently owned wrapper.
        if (supplied != null && supplied != surface) runCatching { supplied.release() }
    }
    private fun onSurfaceAvailable(container: SurfaceContainer) {
        val supplied = container.surface ?: return
        if (!registration.registered) { discardSurface(supplied); return }
        // Ignore transient zero-sized or invalid replacements before detaching
        // a healthy display. The host can resend a usable surface on resize.
        if (!supplied.isValid) {
            if (supplied == surface) release() else discardSurface(supplied)
            return
        }
        if (container.width <= 0 || container.height <= 0 || container.dpi <= 0) {
            discardSurface(supplied)
            return
        }
        if (supplied == surface && width == container.width && height == container.height && dpi == container.dpi && display != null) return
        val preserveViewport = surface == null || (width == container.width && height == container.height)
        // A resized callback can reuse the same Surface. Release only our display, not that Surface.
        if (supplied == surface) surface = null
        release(preserveViewport = preserveViewport)
        surface = supplied
        width = container.width
        height = container.height
        dpi = container.dpi
        val request = ++generation
        runCatching {
            MapLibre.getInstance(context.applicationContext)
            val manager = context.getSystemService(DisplayManager::class.java) ?: error("No display manager")
            val target = manager.createVirtualDisplay("LumaNAV host map", width, height, container.dpi,
                supplied, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) ?: error("No virtual display")
            display = target
            val output = Presentation(context, target.display)
            presentation = output
            val native = MapView(output.context)
            view = native
            native.onCreate(null)
            output.setContentView(native)
            output.show()
            native.onStart()
            native.onResume()
            native.addOnDidFinishRenderingFrameListener(frameListener)
            com.example.ui.components.MapRenderDiagnostics.record(com.example.ui.components.MapDiagnosticKind.HOST,
                com.example.ui.components.MapDiagnosticEvent.CREATED)
            refreshFrameBudget(force = true)
            native.getMapAsync { active ->
                if (request != generation || view !== native) return@getMapAsync
                map = active
                active.uiSettings.isCompassEnabled = false
                active.uiSettings.isTiltGesturesEnabled = false
                active.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(0.0, 0.0), 1.0))
                applyPadding()
                loadStyle(active)
            }
        }.onFailure { release() }
    }
    private fun empty() = FeatureCollection.fromFeatures(emptyArray<Feature>())
    private fun loadStyle(active: MapLibreMap, fallback: Boolean = false) {
        styleTimeout?.let(mainHandler::removeCallbacks)
        styleTimeout = null
        styleFallback = fallback
        markerReady = false
        val request = ++generation
        style = null
        previousRoute = null
        previousProgress = null
        preparedRoute = null
        previousPosition = null
        previousBearing = null
        val uri = if (context.isDarkMode) "https://tiles.openfreemap.org/styles/dark"
            else "https://tiles.openfreemap.org/styles/bright"
        val builder = if (fallback) Style.Builder().fromJson(ROUTE_ONLY_STYLE) else Style.Builder().fromUri(uri)
        if (!fallback) {
            val timeout = Runnable {
                if (request == generation && map === active && style == null) loadStyle(active, true)
            }
            styleTimeout = timeout
            mainHandler.postDelayed(timeout, 12_000L)
        }
        active.setStyle(builder) { loaded ->
            if (request != generation || map !== active) return@setStyle
            styleTimeout?.let(mainHandler::removeCallbacks)
            styleTimeout = null
            loaded.addSource(GeoJsonSource("car-route", empty()))
            loaded.addLayer(LineLayer("car-route-glow", "car-route").withProperties(
                lineColor("#00D9F5"), lineWidth(12f), lineBlur(1.5f), lineOpacity(.25f),
                lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
            loaded.addLayer(LineLayer("car-route-line", "car-route").withProperties(
                lineColor("#00D9F5"), lineWidth(8f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
            loaded.addSource(GeoJsonSource("car-position", empty()))
            markerReady = installDirectionalMarker(loaded, "car-position", "car-heading-layer",
                "car-heading", compact = true, size = 1.25f)
            if (!markerReady) MapRenderDiagnostics.record(MapDiagnosticKind.HOST, MapDiagnosticEvent.MARKER_FAILURE)
            if (!fallback) recovery.consumeReconnect(true, true, true)
            style = loaded
            applyRouteGlowBudget()
            centered = false
            render()
        }
    }
    fun configurationChanged() { map?.let { loadStyle(it) } }
    fun update(snapshot: CarProjectionSnapshot?) {
        // Recover a transient host binder failure without restarting navigation.
        // update() is called on the visible screen, and the ticket applies backoff.
        registerSurface()
        // Thermal conditions evolve while stopped, even with an identical
        // navigation snapshot. Keep the budget timer independent of geometry.
        refreshFrameBudget()
        val changed = snapshot != latest
        latest = snapshot
        refreshNetworkStyle()
        if (changed) render()
    }
    private fun refreshNetworkStyle() {
        val active = map ?: return
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastNetworkCheck >= 0 && now - lastNetworkCheck < 3_000L) return
        lastNetworkCheck = now
        val online = hasValidatedInternet(context)
        recovery.onConnectivity(online)
        if (recovery.consumeReconnect(online, registration.registered, styleFallback)) {
            MapRenderDiagnostics.record(MapDiagnosticKind.HOST, MapDiagnosticEvent.RECONNECT_RETRY)
            loadStyle(active)
        }
    }

    private fun refreshFrameBudget(force: Boolean = false) {
        val native = view ?: return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && lastBudgetCheck >= 0 && now - lastBudgetCheck < 5_000L) return
        lastBudgetCheck = now
        val power = context.getSystemService(PowerManager::class.java)
        val thermal = thermalRecovery.update(if (android.os.Build.VERSION.SDK_INT >= 29)
            power?.currentThermalStatus ?: -1 else -1, now)
        val sample = readDeviceWorkload(context)
        val lowMemory = memoryRecovery.update(sample.lowMemory, now)
        val constrained = initialDevice.constrained || sample.constrained || lowMemory
        val target = DisplayPerformancePolicy.hostMapFps(display?.display?.refreshRate,
            power?.isPowerSaveMode == true, constrained, thermal)
        if (target != appliedFps) {
            native.setMaximumFps(target)
            appliedFps = target
            applyRouteGlowBudget()
        }
    }
    private fun applyRouteGlowBudget() {
        val compact = appliedFps <= 30
        style?.getLayerAs<LineLayer>("car-route-glow")?.setProperties(
            lineWidth(if (compact) 12f else 18f), lineBlur(if (compact) 1.5f else 3.5f),
            lineOpacity(if (compact) .25f else .38f))
    }
    fun recenter() {
        following = true; centered = false; previousPosition = null
        val active = map
        if (active != null && styleFallback && hasValidatedInternet(context)) {
            loadStyle(active)
            return
        }
        val loaded = style
        if (loaded != null && !markerReady) {
            markerReady = installDirectionalMarker(loaded, "car-position", "car-heading-layer",
                "car-heading", compact = true, size = 1.25f)
            if (!markerReady) MapRenderDiagnostics.record(MapDiagnosticKind.HOST, MapDiagnosticEvent.MARKER_FAILURE)
        } else if (active != null && styleFallback && loaded == null) {
            loadStyle(active, fallback = true)
            return
        }
        render()
    }
    private fun onScroll(distanceX: Float, distanceY: Float) {
        if (!distanceX.isFinite() || !distanceY.isFinite()) return
        val active = map ?: return
        following = false
        active.scrollBy(-distanceX, -distanceY, 0)
    }
    private fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        if (!focusX.isFinite() || !focusY.isFinite() || !scaleFactor.isFinite() || scaleFactor <= 0f) return
        val active = map ?: return
        following = false
        val zoom = (active.cameraPosition.zoom + kotlin.math.ln(scaleFactor.toDouble()) / kotlin.math.ln(2.0))
            .coerceIn(3.0,19.0)
        active.setZoom(zoom, android.graphics.PointF(focusX,focusY), 0)
    }

    private fun render() {
        val active = map ?: return
        val loaded = style ?: return
        val snapshot = latest
        val route = snapshot?.route.orEmpty().takeIf { points ->
            points.all { (lat,lon) -> lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0 }
        }.orEmpty()
        val geometryChanged = route != previousRoute
        if (geometryChanged) {
            previousRoute = route
            preparedRoute = RouteMatcher.prepare(route)
        }
        // Phone owns accepted geometric progress. Do not independently snap GPS or
        // trim snapshot.route itself (the host guidance contract uses full geometry).
        val progress = snapshot?.routeProgressFraction ?: 0.0
        if (geometryChanged || previousProgress != progress) {
            previousProgress = progress
            val remaining = preparedRoute?.remainingPoints(progress).orEmpty()
            val feature = if (remaining.size >= 2) Feature.fromGeometry(
                LineString.fromLngLats(remaining.map { Point.fromLngLat(it.second, it.first) })) else null
            loaded.getSourceAs<GeoJsonSource>("car-route")?.setGeoJson(
                feature?.let { FeatureCollection.fromFeatures(arrayOf(it)) } ?: empty())
        }
        val position = snapshot?.position?.takeIf { (lat,lon) ->
            lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
        }
        val bearing = (snapshot?.bearing ?: snapshot?.retainedBearing)?.takeIf { it in 0..359 }
        val outside = following && centered && position != null && width > 0 && height > 0 && runCatching {
            val p = active.projection.toScreenLocation(LatLng(position.first,position.second))
            p.x.isFinite() && p.y.isFinite() &&
                (p.x < -width*.05f || p.x > width*1.05f || p.y < -height*.05f || p.y > height*1.05f)
        }.getOrDefault(false)
        if (position != previousPosition || bearing != previousBearing || !centered && position != null || outside) {
            previousPosition = position
            previousBearing = bearing
            loaded.getSourceAs<GeoJsonSource>("car-position")?.setGeoJson(
                position?.let { FeatureCollection.fromFeatures(arrayOf(
                    Feature.fromGeometry(Point.fromLngLat(it.second, it.first)).apply {
                        addNumberProperty("bearing", bearing ?: active.cameraPosition.bearing)
                    })) } ?: empty())
            val arrow = loaded.getLayerAs<SymbolLayer>("car-heading-layer")
            val showArrow = position != null && markerReady && arrow != null
            arrow?.setProperties(visibility(if (showArrow) Property.VISIBLE else Property.NONE),
                iconOpacity(if (bearing != null) 1f else .60f))
            if (position == null) { centered = false; cameraPacing.reset(); return }
            if (!following) return
            if (bearing != null) lastCameraBearing = bearing.toDouble()
            val camera = CameraPosition.Builder().target(LatLng(position.first, position.second))
                .zoom(16.0).bearing(lastCameraBearing ?: active.cameraPosition.bearing).tilt(0.0).build()
            val update = CameraUpdateFactory.newCameraPosition(camera)
            val duration = cameraPacing.duration(android.os.SystemClock.elapsedRealtime(), snapshot?.bearing != null)
            if (centered && !outside) {
                cadence.open(android.os.SystemClock.elapsedRealtimeNanos(), duration)
                active.easeCamera(update, duration, false)
            } else active.moveCamera(update)
            centered = true
        }
    }
    private fun onVisibleAreaChanged(visibleArea: Rect) {
        viewport.visible(HostViewportPolicy.Bounds(visibleArea.left, visibleArea.top, visibleArea.right, visibleArea.bottom))
        applyPadding()
    }
    private fun onStableAreaChanged(stableArea: Rect) {
        viewport.stable(HostViewportPolicy.Bounds(stableArea.left, stableArea.top, stableArea.right, stableArea.bottom))
        applyPadding()
    }
    private fun applyPadding() {
        val safe = viewport.padding(width, height) ?: return
        map?.setPadding(safe.left, safe.top, safe.right, safe.bottom)
    }
    private fun onSurfaceDestroyed(container: SurfaceContainer) {
        if (container.surface == surface) release()
    }
    private fun release(preserveViewport: Boolean = false) {
        generation++
        appliedFps = 0; lastBudgetCheck = -1L
        styleTimeout?.let(mainHandler::removeCallbacks)
        styleTimeout = null; styleFallback = false; markerReady = false
        recovery = MapOfflineRecoveryPolicy(); lastNetworkCheck = -1L
        lastCameraBearing = null; cameraPacing.reset()
        map = null; style = null; centered = false; following = true
        previousRoute = null; previousProgress = null; preparedRoute = null
        previousPosition = null; previousBearing = null
        cadence.stop()?.let {
            com.example.ui.components.MapRenderDiagnostics.recordCadence(com.example.ui.components.MapDiagnosticKind.HOST, it)
        }
        view?.let { native ->
            runCatching { native.removeOnDidFinishRenderingFrameListener(frameListener) }
            com.example.ui.components.MapRenderDiagnostics.record(com.example.ui.components.MapDiagnosticKind.HOST,
                com.example.ui.components.MapDiagnosticEvent.DISPOSED)
            runCatching { native.onPause() }
            runCatching { native.onStop() }
            runCatching { native.onDestroy() }
        }
        view = null
        runCatching { presentation?.dismiss() }; presentation = null
        runCatching { display?.release() }; display = null
        runCatching { surface?.release() }; surface = null
        if (!preserveViewport) viewport.clear()
        dpi = 0
    }
}
