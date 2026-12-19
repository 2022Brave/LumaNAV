package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsNotFixed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.core.performance.LocalDisplayPerformance
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.maps.MapOfflineRecoveryPolicy
import com.example.data.maps.ROUTE_ONLY_STYLE
import com.example.data.maps.hasValidatedInternet
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.backgroundColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionBase
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionColor
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionHeight
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineBlur
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val AUVIONYX_DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"
private const val ROUTE_SOURCE_ID = "auvionyx-live-route"
private const val ROUTE_LAYER_ID = "auvionyx-live-route-line"
private const val ROUTE_GLOW_LAYER_ID = "lumanav-route-ahead-glow"
private const val REFERENCE_SOURCE_ID = "lumanav-imported-reference"
private const val REFERENCE_LAYER_ID = "lumanav-imported-reference-line"
private const val POSITION_SOURCE_ID = "auvionyx-live-position"
private const val POSITION_LAYER_ID = "auvionyx-live-position-dot"

/**
 * Native MapLibre map shared by the Maps screen and HUD.
 * Map state stays separate from the UI: route and location are GeoJSON overlays.
 * User gestures temporarily pause camera-follow; the location puck continues updating.
 */
@Composable
fun NativeMapLibreView(
    currentLocation: Pair<Double, Double>?,
    routePoints: List<Pair<Double, Double>>,
    headingDegrees: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    show3DBuildings: Boolean = false,
    styleUri: String = AUVIONYX_DARK_STYLE,
    attributionBottomMarginDp: Int = 0,
    wireframeMode: Boolean = false,
    ambientMode: Boolean = false,
    experimentalPreview: Boolean = false,
    experimentalRefraction: Boolean = false,
    travelBearing: Int? = null,
    livePosition: Boolean = true,
    onPreviewStatus: (String) -> Unit = {},
    navigating: Boolean = false,
    trustedSpeedKmh: Int? = null,
    nextTurnDistance: String? = null,
    forwardLook: Boolean = false,
    projectionMode: Boolean = false,
    referenceTracks: List<List<Pair<Double, Double>>> = emptyList(),
    routeProgressFraction: Double = 0.0,
    retainedTravelBearing: Int? = null,
    allowRouteSnap: Boolean = true
) {
    val context = LocalContext.current
    val facing = LocalMapFacing.current ?: rememberMapFacing(travelBearing.takeIf { livePosition }, currentLocation,
        enabled = !experimentalPreview, retainedCourse = retainedTravelBearing.takeIf { navigating })
    val cameraHeading = if (experimentalPreview) headingDegrees else facing.degrees ?: headingDegrees
    val framingPolicy = remember { com.example.core.cockpit.NavigationFramingPolicy() }
    val framing = remember(navigating, livePosition, trustedSpeedKmh, nextTurnDistance, travelBearing,
        ambientMode, experimentalPreview, show3DBuildings, wireframeMode, forwardLook) {
        framingPolicy.profile(navigating && !experimentalPreview && livePosition,
            trustedSpeedKmh.takeIf { livePosition }, com.example.core.cockpit.NavigationFramingPolicy.distanceMeters(nextTurnDistance),
            travelBearing != null, ambientMode, show3DBuildings, wireframeMode, forwardLook)
    }
    fun followCamera(lat: Double, lon: Double): CameraPosition {
        val center = com.example.core.cockpit.NavigationFramingPolicy.ahead(lat, lon,
            travelBearing, framing.lookAheadMeters)
        return CameraPosition.Builder().target(LatLng(center.first, center.second))
            .zoom(framing.zoom).bearing(cameraHeading.toDouble()).tilt(framing.tilt).build()
    }
    val performanceState = LocalDisplayPerformance.current
    val performance = performanceState.decision
    val displayBudget = performanceState.activeHz.takeIf { it.isFinite() && it > 0f }
        ?.let { kotlin.math.round(it).toInt().coerceAtLeast(1) }
    val mapBudget = minOf(performance.mapFps, displayBudget ?: performance.mapFps)
    // Older, memory-constrained head units benefit from a predictable map budget.
    // Detect capabilities instead of relying on a vendor/model string.
    val legacyConstrained = remember(context) {
        val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        if (am != null) am.getMemoryInfo(info)
        am?.isLowRamDevice == true || (android.os.Build.VERSION.SDK_INT <= 30 &&
            info.totalMem in 1L..(4_500L * 1024L * 1024L))
    }
    val requestedMapFps = when {
        ambientMode || experimentalPreview || legacyConstrained || performanceState.batterySaver || performanceState.thermalStatus >= 3 -> minOf(30, mapBudget)
        performanceState.thermalStatus == 2 -> minOf(45, mapBudget)
        else -> mapBudget
    }
    val workloadGuard = remember { MapWorkloadGuard() }
    var workloadLimited by remember { mutableStateOf(false) }
    val mapFps = if (workloadLimited) MapWorkloadGuard.limitedFps(requestedMapFps) else requestedMapFps
    val reducedMotion = (LocalCameraMotionReduced.current ?: com.example.ui.theme.LocalAuvionyxMotion.current.reducedMotion) ||
        !android.animation.ValueAnimator.areAnimatorsEnabled() || performanceState.thermalStatus >= 3
    val moving = livePosition && travelBearing != null && (trustedSpeedKmh ?: 0) >= 5
    val lifecycleOwner = LocalLifecycleOwner.current
    var surfaceGeneration by remember(context, lifecycleOwner) { mutableStateOf(0) }
    var automaticSurfaceRecoveryUsed by remember(context, lifecycleOwner) { mutableStateOf(false) }
    val mapView = remember(context, lifecycleOwner, surfaceGeneration) {
        runCatching {
            MapLibre.getInstance(context.applicationContext)
            // Compose clips and transforms this native view during module transitions.
            MapView(context, MapLibreMapOptions().textureMode(true)).apply { onCreate(null) }
        }.onFailure { android.util.Log.e("LumaNAVMap", "Native map initialization failed", it) }.getOrNull()
    }
    if (mapView == null) {
        Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Surface(onClick = { surfaceGeneration += 1 }, color = Color(0xDD07111D), shape = CircleShape) {
                Text("Map renderer unavailable · retry", color = Color.White, modifier = Modifier.padding(16.dp))
            }
        }
        return
    }
    LaunchedEffect(mapView) { com.example.data.maps.MapCacheConfiguration.initialize(context.applicationContext) }
    val mapLifecycle = remember(mapView) {
        MapLifecycleBalance(mapView::onStart, mapView::onResume, mapView::onPause, mapView::onStop, mapView::onDestroy)
    }
    val styleRequests = remember(mapView) { MapStyleRequestGate() }
    var mapLibreMap by remember(mapView) { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember(mapView) { mutableStateOf<Style?>(null) }
    var styleLoaded by remember(mapView) { mutableStateOf(false) }
    var markerReady by remember(mapView) { mutableStateOf(false) }
    var receivedFrame by remember(mapView) { mutableStateOf(false) }
    var styleError by remember(mapView) { mutableStateOf<String?>(null) }
    var cameraFollowEnabled by remember(mapView) { mutableStateOf(true) }
    var gestureEpoch by remember(mapView) { mutableStateOf(0) }
    var retainedMarkerBearing by remember(mapView) { mutableStateOf<Int?>(null) }
    LaunchedEffect(livePosition, travelBearing, mapView) {
        if (!livePosition) retainedMarkerBearing = null
        else if (travelBearing != null) retainedMarkerBearing = travelBearing
    }
    val markerBearing = com.example.core.cockpit.MapFacingPolicy.marker(
        livePosition, travelBearing, retainedTravelBearing ?: retainedMarkerBearing, facing.degrees ?: cameraHeading)
    val courseKnown = travelBearing != null || retainedTravelBearing != null || retainedMarkerBearing != null
    var retryToken by remember(mapView) { mutableStateOf(0) }
    var hasCenteredOnFix by remember(mapView) { mutableStateOf(false) }
    var resumeEpoch by remember(mapView) { mutableStateOf(0) }
    var online by remember(mapView) { mutableStateOf(hasValidatedInternet(context)) }
    var routeOnly by remember(mapView) { mutableStateOf(false) }
    var routeOnlyReady by remember(mapView) { mutableStateOf(false) }
    val offlineRecovery = remember(mapView) { MapOfflineRecoveryPolicy() }
    LaunchedEffect(lifecycleOwner, mapView) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                online = hasValidatedInternet(context)
                delay(if (online) 5_000L else 2_000L)
            }
        }
    }
    val cameraPolicy = remember(mapView) { MapCameraUpdatePolicy() }
    val cameraPacing = remember(mapView) { CameraPacingPolicy() }
    val recovery = remember(mapView, styleUri, wireframeMode, show3DBuildings) { MapRecoveryBudget() }
    val currentTiltEnabled by rememberUpdatedState(show3DBuildings)
    val currentRecovery by rememberUpdatedState(recovery)
    val previewStatus by rememberUpdatedState(onPreviewStatus)
    val diagnosticKind = if (experimentalPreview) MapDiagnosticKind.PREVIEW else if (ambientMode) MapDiagnosticKind.AOD
        else if (projectionMode) MapDiagnosticKind.HUD else MapDiagnosticKind.NORMAL
    val frameCadence = remember(mapView) { MapFrameCadence() }
    @Suppress("DEPRECATION")
    val currentMapBudget by rememberUpdatedState(requestedMapFps)
    val frameListener = remember(mapView, diagnosticKind) {
        MapView.OnDidFinishRenderingFrameListener { _, _, _ ->
            if (styleLoaded && !receivedFrame && !mapLifecycle.isDestroyed) receivedFrame = true
            frameCadence.record(android.os.SystemClock.elapsedRealtimeNanos())?.let {
                MapRenderDiagnostics.recordCadence(diagnosticKind, it)
                val limited = workloadGuard.observe(it, currentMapBudget, android.os.SystemClock.elapsedRealtime())
                if (limited != workloadLimited) workloadLimited = limited
            }
        }
    }
    DisposableEffect(mapView, frameListener) {
        val registered = runCatching { mapView.addOnDidFinishRenderingFrameListener(frameListener) }.isSuccess
        onDispose {
            frameCadence.stop()?.let { MapRenderDiagnostics.recordCadence(diagnosticKind, it) }
            if (registered && !mapLifecycle.isDestroyed)
                runCatching { mapView.removeOnDidFinishRenderingFrameListener(frameListener) }
        }
    }
    // Keep optical experiments separate from navigation and release GPU effects
    // immediately when the device enters an elevated thermal/power-saving state.
    val refractionAllowed = experimentalPreview && experimentalRefraction &&
        !performanceState.batterySaver && performanceState.thermalStatus in 0..1 &&
        !reducedMotion && !workloadLimited
    LaunchedEffect(mapView, lifecycleOwner, experimentalPreview, experimentalRefraction, refractionAllowed) {
        if (refractionAllowed && android.os.Build.VERSION.SDK_INT >= 33) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val cleanup = ExperimentalMapRefraction.attach(mapView) { previewStatus(it) }
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    cleanup()
                }
            }
        } else if (experimentalPreview) {
            previewStatus(when {
                !experimentalRefraction -> "Effect off · original map"
                android.os.Build.VERSION.SDK_INT < 33 -> "Shader requires Android 13 · original map"
                else -> "Optical budget limited · original map"
            })
        }
    }

    val forcedFollow by rememberUpdatedState(projectionMode || ambientMode)
    val cameraGestureListener = remember(mapView) {
        MapLibreMap.OnCameraMoveStartedListener { reason ->
            if (!forcedFollow && reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                cameraFollowEnabled = false
                gestureEpoch++
                cameraPolicy.reset()
                cameraPacing.reset()
            }
        }
    }
    LaunchedEffect(projectionMode, ambientMode, mapLibreMap, show3DBuildings) {
        val locked = projectionMode || ambientMode
        mapLibreMap?.uiSettings?.apply {
            setAllGesturesEnabled(!locked)
            isTiltGesturesEnabled = !locked && show3DBuildings
        }
        if (locked) {
            cameraPolicy.reset()
            cameraPacing.reset()
            cameraFollowEnabled = true
            resumeEpoch++
        }
    }
    // A new route supersedes a pan or an imported-track overview, even at a stop.
    LaunchedEffect(navigating, routePoints, mapView) {
        if (navigating) {
            cameraPolicy.reset()
            cameraFollowEnabled = true
            resumeEpoch++
        }
    }
    // Recover from an accidental pan during guidance while driving; parked
    // exploration and explicit imported reference views remain untouched.
    LaunchedEffect(cameraFollowEnabled, gestureEpoch, navigating, moving, livePosition, mapView) {
        if (!cameraFollowEnabled && navigating && moving && livePosition) {
            delay(8000L)
            cameraPolicy.reset()
            cameraPacing.reset()
            cameraFollowEnabled = true
            resumeEpoch++
        }
    }
    val mapFailureListener = remember(mapView) {
        MapView.OnDidFailLoadingMapListener { message ->
            // Tile failures can happen after the base style is already visible. Do not
            // replace a working/partially rendered map with the full-screen error state.
            if (!mapLifecycle.isDestroyed) {
                MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.FAILURE)
                styleError = message.take(180).ifBlank { "Some map resources could not be loaded." }
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = mapLifecycle.start()
            override fun onResume(owner: LifecycleOwner) {
                mapLifecycle.resume()
                // Preserve a usable cached/route-only style across resume. Reconnect
                // and explicit retry are the only recovery paths for loaded styles.
                if (!styleLoaded && !routeOnly && styleError != null && hasValidatedInternet(context)) {
                    currentRecovery.reset(); retryToken += 1
                }
                // A prior frame does not prove that the resumed texture is drawing.
                // Re-arm readiness so a lost GL surface cannot stay silently black.
                receivedFrame = false
                mapView.invalidate()
                cameraPolicy.reset()
                cameraPacing.reset()
                resumeEpoch++
            }
            override fun onPause(owner: LifecycleOwner) {
                frameCadence.stop()?.let { MapRenderDiagnostics.recordCadence(diagnosticKind, it) }
                mapLifecycle.pause()
            }
            override fun onStop(owner: LifecycleOwner) = mapLifecycle.stop()
            override fun onDestroy(owner: LifecycleOwner) {
                styleRequests.invalidate()
                if (!mapLifecycle.isDestroyed) {
                    mapView.removeOnDidFailLoadingMapListener(mapFailureListener)
                    mapLibreMap?.removeOnCameraMoveStartedListener(cameraGestureListener)
                    mapLifecycle.destroy()
                }
            }
        }
        MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.CREATED)
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.addOnDidFailLoadingMapListener(mapFailureListener)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!mapLifecycle.isDestroyed) {
                mapView.removeOnDidFailLoadingMapListener(mapFailureListener)
                mapLibreMap?.removeOnCameraMoveStartedListener(cameraGestureListener)
                styleRequests.invalidate()
                mapLifecycle.destroy()
            }
            MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.DISPOSED)
            mapLibreMap = null
            loadedStyle = null
        }
    }


    LaunchedEffect(mapLibreMap, mapFps) {
        if (mapLibreMap != null && !mapLifecycle.isDestroyed) mapView.setMaximumFps(mapFps.coerceAtLeast(1))
    }

    LaunchedEffect(mapLibreMap, show3DBuildings, projectionMode) {
        if (!mapLifecycle.isDestroyed) mapLibreMap?.uiSettings?.let { ui ->
            ui.isTiltGesturesEnabled = show3DBuildings && !projectionMode
            ui.isScrollGesturesEnabled = !projectionMode
            ui.isZoomGesturesEnabled = !projectionMode
            ui.isRotateGesturesEnabled = !projectionMode
        }
    }

    LaunchedEffect(mapLibreMap, attributionBottomMarginDp) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (mapLifecycle.isDestroyed) return@LaunchedEffect
        val bottom = (attributionBottomMarginDp.coerceAtLeast(0) * context.resources.displayMetrics.density).toInt()
        map.uiSettings.setLogoMargins(12, 0, 0, bottom)
        map.uiSettings.setAttributionGravity(android.view.Gravity.BOTTOM or android.view.Gravity.END)
        map.uiSettings.setAttributionMargins(0, 0, 12, bottom)
    }

    // Exactly one style request path, including the initial load and retry.
    LaunchedEffect(retryToken, mapLibreMap, styleUri, wireframeMode, show3DBuildings, routeOnly, ambientMode, experimentalPreview) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!mapLifecycle.isDestroyed) {
            val request = styleRequests.begin()
            MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.STYLE_REQUEST)
            cameraPolicy.reset()
            cameraPacing.reset()
            styleLoaded = false
            receivedFrame = false
            styleError = null
            loadedStyle = null
            routeOnlyReady = false
            markerReady = false
            val loadingFallback = routeOnly
            val builder = if (loadingFallback) Style.Builder().fromJson(ROUTE_ONLY_STYLE) else Style.Builder().fromUri(styleUri)
            map.setStyle(builder) { style ->
                if (mapLifecycle.isDestroyed || !styleRequests.isCurrent(request)) return@setStyle
                if (!loadingFallback && show3DBuildings && !legacyConstrained) addLumaNav3DBuildings(style)
                if (!ambientMode && !projectionMode && !experimentalPreview) runCatching {
                    style.addSource(GeoJsonSource(REFERENCE_SOURCE_ID, emptyFeatureCollection()))
                    style.addLayer(LineLayer(REFERENCE_LAYER_ID, REFERENCE_SOURCE_ID).withProperties(
                        lineColor("#E9AE63"), lineWidth(3.5f), lineOpacity(.8f),
                        org.maplibre.android.style.layers.PropertyFactory.lineDasharray(arrayOf(2f, 2f)),
                        lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
                }
                if (style.getSource(ROUTE_SOURCE_ID) == null) {
                    style.addSource(GeoJsonSource(ROUTE_SOURCE_ID, emptyFeatureCollection()))
                    // One shared source for the halo and core. Neither can retain
                    // travelled segments independently of the other.
                    style.addLayer(LineLayer(ROUTE_GLOW_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                        lineColor("#00D9F5"), lineWidth(16f), lineBlur(3f), lineOpacity(.32f),
                        lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
                        visibility(Property.NONE)))
                    style.addLayer(
                        LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                            lineColor("#00D9F5"),
                            lineWidth(8f),
                            lineCap(Property.LINE_CAP_ROUND),
                            lineJoin(Property.LINE_JOIN_ROUND)
                        )
                    )
                }
                if (style.getSource(POSITION_SOURCE_ID) == null) {
                    style.addSource(GeoJsonSource(POSITION_SOURCE_ID, emptyFeatureCollection()))
                    style.addLayer(
                        CircleLayer(POSITION_LAYER_ID, POSITION_SOURCE_ID).withProperties(
                            circleRadius(if (ambientMode) 8.5f else if (wireframeMode) 10f else 10.5f),
                            visibility(Property.NONE),
                            circleColor("#89949B"),
                            circleStrokeColor("#FFFFFF"),
                            circleStrokeWidth(2.2f)
                        )
                    )
                }
                // Live fixes require a directional symbol; a neutral circle is only for stale fixes.
                markerReady = installDirectionalMarker(style, POSITION_SOURCE_ID,
                    "lumanav-bearing-layer", "lumanav-bearing-arrow",
                    compact = ambientMode || wireframeMode || experimentalPreview,
                    size = if (ambientMode) 1.05f else if (wireframeMode) 1.15f else .92f,
                    context = context.applicationContext)
                if (!markerReady) MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.MARKER_FAILURE)
                if (wireframeMode) applyLumaNavWireframe(style, ambientMode)
                else if (!loadingFallback && styleUri == AUVIONYX_DARK_STYLE) {
                    improveDarkRoadContrast(style)
                    improveDarkRoadLabels(style)
                }
                styleError = null
                loadedStyle = style
                styleLoaded = true
                routeOnlyReady = loadingFallback
                MapRenderDiagnostics.record(diagnosticKind, if (loadingFallback) MapDiagnosticEvent.ROUTE_ONLY_READY else MapDiagnosticEvent.STYLE_READY)
            }
        }
    }

    LaunchedEffect(styleLoaded, styleError, retryToken, routeOnly, mapLibreMap, online) {
        if (mapLibreMap != null && !styleLoaded && styleError == null) {
            delay(if (routeOnly) 8_000L else if (online) 15_000L else 5_000L)
            if (!styleLoaded && styleError == null) {
                MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.TIMEOUT)
                styleError = if (routeOnly) "Route display unavailable" else "Map is taking too long."
            }
        }
    }

    // A cached or partially rendered map is preferable to destroying a working style.
    // Only fall back when the remote style has not loaded at all. Never imply a
    // route-only display contains roads. No network downloads are initiated here.
    LaunchedEffect(styleLoaded, styleError, routeOnly, mapLibreMap) {
        if (mapLibreMap != null && !mapLifecycle.isDestroyed &&
            offlineRecovery.shouldUseFallback(styleLoaded, styleError != null, routeOnly)) {
            styleRequests.invalidate()
            routeOnly = true
            MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.ROUTE_ONLY_REQUEST)
        }
    }
    LaunchedEffect(online, resumeEpoch, routeOnlyReady, routeOnly, styleLoaded, styleError) {
        offlineRecovery.onConnectivity(online)
        if (!mapLifecycle.isDestroyed && offlineRecovery.consumeReconnect(online, mapLifecycle.isResumed,
                routeOnlyReady || (styleError != null && (routeOnly || !styleLoaded)))) {
            MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.RECONNECT_RETRY)
            recovery.reset()
            routeOnly = false
            retryToken += 1
        }
    }

    LaunchedEffect(routeOnlyReady, online, resumeEpoch, recovery, ambientMode) {
        if (ambientMode && routeOnlyReady && online) {
            delay(5_000L)
            if (!mapLifecycle.isDestroyed && mapLifecycle.isResumed && routeOnlyReady && online && recovery.tryConsume()) {
                MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.AUTO_RETRY)
                routeOnly = false
                retryToken += 1
            }
        }
    }

    // getMapAsync can fail to deliver a map on older GL drivers. Bound the
    // initial wait as well as the style/frame wait, and expose a retry action.
    LaunchedEffect(mapView, mapLibreMap, lifecycleOwner) {
        if (mapLibreMap == null) lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(8_000L)
            if (!mapLifecycle.isDestroyed && mapLibreMap == null) {
                if (!automaticSurfaceRecoveryUsed) {
                    automaticSurfaceRecoveryUsed = true
                    MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.AUTO_RETRY)
                    surfaceGeneration += 1
                } else {
                    MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.TIMEOUT)
                    styleError = "Map renderer unavailable · retry"
                }
            }
        }
    }

    // Style readiness does not establish that the native surface rendered a frame.
    LaunchedEffect(styleLoaded, receivedFrame, online, resumeEpoch, routeOnlyReady, retryToken) {
        if (styleLoaded && !receivedFrame) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(6_000L)
                if (!mapLifecycle.isDestroyed && !receivedFrame && styleLoaded) {
                    // A route-only style needs a rendered frame too. Even offline,
                    // report a failed surface rather than spinning forever.
                    if (!automaticSurfaceRecoveryUsed) {
                        automaticSurfaceRecoveryUsed = true
                        MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.AUTO_RETRY)
                        surfaceGeneration += 1
                    } else if ((online || routeOnlyReady) && recovery.tryConsume()) {
                        MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.AUTO_RETRY)
                        retryToken += 1
                    } else {
                        MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.TIMEOUT)
                        styleError = if (routeOnlyReady) "Route display rendering delayed" else "Map rendering delayed · retry"
                    }
                }
            }
        }
    }

    fun retryRemoteStyle() {
        if (mapLifecycle.isDestroyed) return
        val connected = hasValidatedInternet(context)
        if (mapLibreMap == null || (styleLoaded && !receivedFrame)) {
            automaticSurfaceRecoveryUsed = true
            surfaceGeneration += 1
            return
        }
        if (!connected && !routeOnlyReady) return
        recovery.reset()
        routeOnly = !connected
        hasCenteredOnFix = false
        retryToken += 1
    }

    // Prepare the route once per replacement, then trim only from the accepted
    // along-route fraction. No new GPS matching, per-frame loop, or style reload.
    var routeGeometry by remember(routePoints) { mutableStateOf<com.example.data.maps.PreparedRoute?>(null) }
    val latestRouteRenderState by rememberUpdatedState(routePoints to routeProgressFraction)
    LaunchedEffect(loadedStyle, routePoints) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (mapLifecycle.isDestroyed) return@LaunchedEffect
        val routeSource = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID) ?: return@LaunchedEffect
        // Clear the old geometry immediately when a reroute or destination changes.
        routeSource.setGeoJson(emptyFeatureCollection())
        val prepared = withContext(Dispatchers.Default) {
            com.example.data.maps.RouteMatcher.prepare(routePoints)
        } ?: return@LaunchedEffect
        routeGeometry = prepared
        snapshotFlow { latestRouteRenderState }.collectLatest { (geometry, fraction) ->
            if (geometry != routePoints) return@collectLatest
            val features = withContext(Dispatchers.Default) {
                val remaining = prepared.remainingPoints(fraction)
                if (remaining.size >= 2) FeatureCollection.fromFeatures(arrayOf(
                    Feature.fromGeometry(LineString.fromLngLats(remaining.map { (lat,lon) ->
                        Point.fromLngLat(lon,lat)
                    }))))
                else emptyFeatureCollection()
            }
            if (!mapLifecycle.isDestroyed && loadedStyle === style && latestRouteRenderState.first == routePoints)
                routeSource.setGeoJson(features)
        }
    }
    // Static two-layer glow, with a lower-cost, thinner halo on AOD and
    // constrained profiles. Paused/planned routes are deliberately muted.
    val compactRouteGlow = ambientMode || legacyConstrained || performanceState.batterySaver ||
        performanceState.thermalStatus >= 2 || workloadLimited
    LaunchedEffect(loadedStyle, navigating, compactRouteGlow) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (mapLifecycle.isDestroyed) return@LaunchedEffect
        style.getLayerAs<LineLayer>(ROUTE_GLOW_LAYER_ID)?.setProperties(
            visibility(if (navigating) Property.VISIBLE else Property.NONE),
            lineWidth(if (compactRouteGlow) 12f else 18f),
            lineBlur(if (compactRouteGlow) 1.5f else 3.5f),
            lineOpacity(if (compactRouteGlow) .25f else .38f))
        style.getLayerAs<LineLayer>(ROUTE_LAYER_ID)?.setProperties(
            lineColor(if (navigating) "#00D9F5" else "#50828D"),
            lineWidth(if (navigating) 8f else 3.5f),
            lineOpacity(if (navigating) 1f else .65f))
    }

    LaunchedEffect(loadedStyle, referenceTracks) {
        val style = loadedStyle ?: return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(REFERENCE_SOURCE_ID) ?: return@LaunchedEffect
        val features = withContext(Dispatchers.Default) {
            val valid = referenceTracks.take(256).filter { segment ->
                segment.size >= 2 && segment.all { (lat, lon) ->
                    lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
                }
            }
            FeatureCollection.fromFeatures(valid.map { segment ->
                Feature.fromGeometry(LineString.fromLngLats(segment.map { (lat,lon) -> Point.fromLngLat(lon,lat) }))
            }.toTypedArray())
        }
        if (!mapLifecycle.isDestroyed && loadedStyle === style) source.setGeoJson(features)
    }
    // Import does not interrupt active guidance. Explicit reference overview only
    // when no journey is active; re-center remains available afterwards.
    LaunchedEffect(referenceTracks, loadedStyle) {
        if (referenceTracks.isEmpty() || navigating || routePoints.isNotEmpty() || loadedStyle == null || mapLifecycle.isDestroyed) return@LaunchedEffect
        val active = mapLibreMap ?: return@LaunchedEffect
        val points = referenceTracks.flatten()
        if (points.size < 2) return@LaunchedEffect
        runCatching {
            val bounds = org.maplibre.android.geometry.LatLngBounds.Builder()
            points.forEach { (lat,lon) -> bounds.include(LatLng(lat,lon)) }
            active.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 64))
            cameraFollowEnabled = false
        }
    }

    // Display-only correction. Never feed this point back into routing or arrival.
    val markerLocation = remember(currentLocation, routeGeometry, routeProgressFraction, navigating, livePosition, allowRouteSnap) {
        val raw = currentLocation
        val geometry = routeGeometry
        if (raw != null && geometry != null && navigating && livePosition && allowRouteSnap &&
            routeProgressFraction in 0.0..1.0 && routeProgressFraction > 0.0) {
            val snapped = geometry.pointAtFraction(routeProgressFraction)
            val delta = com.example.data.maps.DestinationSearchRepository.distanceMeters(
                raw.first, raw.second, snapped.first, snapped.second)
            if (com.example.core.cockpit.MapFacingPolicy.canSnap(routeProgressFraction, delta)) snapped else raw
        } else raw
    }
    LaunchedEffect(loadedStyle, markerLocation, markerBearing, livePosition) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (mapLifecycle.isDestroyed) return@LaunchedEffect
        val positionSource = style.getSourceAs<GeoJsonSource>(POSITION_SOURCE_ID)
        positionSource?.setGeoJson(markerLocation?.takeIf { (latitude, longitude) ->
            latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0
        }?.let { (latitude, longitude) ->
            val feature = Feature.fromGeometry(Point.fromLngLat(longitude, latitude))
            feature.addNumberProperty("bearing", markerBearing ?: 0)
            FeatureCollection.fromFeatures(arrayOf(feature))
        } ?: emptyFeatureCollection())
    }
    LaunchedEffect(loadedStyle, livePosition, courseKnown, markerLocation != null, markerReady) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (mapLifecycle.isDestroyed) return@LaunchedEffect
        val arrow = style.getLayerAs<SymbolLayer>("lumanav-bearing-layer")
        val visual = MarkerLayerPolicy.visual(markerLocation != null, livePosition, markerReady && arrow != null)
        arrow?.setProperties(visibility(if (visual == MarkerVisual.LIVE_ARROW) Property.VISIBLE else Property.NONE),
            org.maplibre.android.style.layers.PropertyFactory.iconOpacity(if (courseKnown || experimentalPreview) 1f else .60f))
        style.getLayerAs<CircleLayer>(POSITION_LAYER_ID)?.setProperties(
            visibility(if (visual == MarkerVisual.STALE_POSITION) Property.VISIBLE else Property.NONE))
    }
    LaunchedEffect(loadedStyle, currentLocation, cameraHeading, cameraFollowEnabled, routePoints.firstOrNull(), framing, ambientMode, projectionMode, reducedMotion, moving, livePosition, resumeEpoch) {
        if (loadedStyle == null || mapLifecycle.isDestroyed || (!cameraFollowEnabled && !projectionMode && !ambientMode)) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        if (currentLocation != null) {
            val (latitude, longitude) = currentLocation
            if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return@LaunchedEffect
            val offscreen = livePosition && hasCenteredOnFix && mapView.width > 0 && mapView.height > 0 &&
                runCatching {
                    val point = map.projection.toScreenLocation(LatLng(latitude, longitude))
                    point.x.isFinite() && point.y.isFinite() &&
                        (point.x < mapView.width * .10f || point.x > mapView.width * .90f ||
                         point.y < mapView.height * .10f || point.y > mapView.height * .90f)
                }.getOrDefault(false)
            val shouldMove = cameraPolicy.shouldUpdate(latitude, longitude, cameraHeading.toDouble(),
                framing.tilt > 0.0, ambientMode, framing, moving)
            if (shouldMove || offscreen) {
                val camera = followCamera(latitude, longitude)
                val duration = cameraPacing.duration(android.os.SystemClock.elapsedRealtime(), moving)
                val update = CameraUpdateFactory.newCameraPosition(camera)
                if (!hasCenteredOnFix || reducedMotion || offscreen) {
                    map.moveCamera(update)
                } else if (moving) {
                    // Native linear easing tracks measured fixes over most of the fix interval.
                    // Do not extrapolate a future GPS point or run a Compose animation loop.
                    frameCadence.open(android.os.SystemClock.elapsedRealtimeNanos(), duration)
                    map.easeCamera(update, duration, false)
                } else if (ambientMode) {
                    map.moveCamera(update)
                } else {
                    map.easeCamera(update, duration, true)
                }
                hasCenteredOnFix = true
            }
        } else if (routePoints.size >= 2 && !hasCenteredOnFix) {
            val (lat, lon) = routePoints.first()
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), 12.0))
            hasCenteredOnFix = true
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        key(mapView) {
        AndroidView(
            modifier = Modifier.matchParentSize().background(Color.Black),
            factory = {
            mapView.apply {
                setBackgroundColor(Color.Black.toArgb())
                getMapAsync { map ->
                    if (mapLifecycle.isDestroyed) return@getMapAsync
                    map.uiSettings.isCompassEnabled = false
                    if (attributionBottomMarginDp > 0) {
                        val bottomMarginPx = (attributionBottomMarginDp * context.resources.displayMetrics.density).toInt()
                        map.uiSettings.setLogoMargins(12, 0, 0, bottomMarginPx)
                        map.uiSettings.setAttributionGravity(android.view.Gravity.BOTTOM or android.view.Gravity.END)
                        map.uiSettings.setAttributionMargins(0, 0, 12, bottomMarginPx)
                    }
                    map.uiSettings.isRotateGesturesEnabled = !projectionMode && !ambientMode
                    map.uiSettings.isScrollGesturesEnabled = !projectionMode && !ambientMode
                    map.uiSettings.isZoomGesturesEnabled = !projectionMode && !ambientMode
                    map.uiSettings.isTiltGesturesEnabled = currentTiltEnabled && !projectionMode && !ambientMode
                    map.addOnCameraMoveStartedListener(cameraGestureListener)
                    val initial = currentLocation ?: routePoints.firstOrNull()
                    map.cameraPosition = CameraPosition.Builder()
                        .target(if (initial != null) LatLng(initial.first, initial.second) else LatLng(0.0, 0.0))
                        .zoom(if (initial != null) 14.0 else 1.0)
                        .build()
                    mapLibreMap = map
                }
            }
        },
            update = { /* Native map view is retained. */ }
        )
        }
        if (!projectionMode && !experimentalPreview && (!ambientMode || !cameraFollowEnabled)) Surface(
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            shape = CircleShape,
            color = Color(0xCC07111D),
            contentColor = accent
        ) {
            IconButton(
                onClick = {
                    cameraFollowEnabled = true
                    cameraPolicy.reset()
                    cameraPacing.reset()
                    currentLocation?.let { (lat, lon) ->
                        hasCenteredOnFix = true
                        if (ambientMode || reducedMotion) {
                            mapLibreMap?.moveCamera(CameraUpdateFactory.newCameraPosition(followCamera(lat, lon)))
                        } else mapLibreMap?.animateCamera(
                            CameraUpdateFactory.newCameraPosition(followCamera(lat, lon)),
                            500
                        )
                    }
                }
            ) {
                Icon(
                    imageVector = if (cameraFollowEnabled) Icons.Outlined.GpsFixed else Icons.Outlined.GpsNotFixed,
                    contentDescription = if (cameraFollowEnabled) "Camera following location" else "Recenter and follow location",
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        val markerUnavailable = styleLoaded && MarkerLayerPolicy.visual(markerLocation != null, livePosition, markerReady) == MarkerVisual.ARROW_UNAVAILABLE
        if (styleLoaded && (routeOnlyReady || !online || styleError != null || markerUnavailable)) {
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = (attributionBottomMarginDp + 26).dp)
                    .clickable(enabled = markerUnavailable || online && (routeOnlyReady || styleError != null)) {
                         val style = loadedStyle
                         if (markerUnavailable && style != null) {
                             // Preserve cached roads and route geometry while retrying the arrow.
                             markerReady = installDirectionalMarker(style, POSITION_SOURCE_ID,
                                 "lumanav-bearing-layer", "lumanav-bearing-arrow",
                                 compact = true, size = if (ambientMode) 1.05f else if (wireframeMode) 1.15f else .92f)
                             if (!markerReady) MapRenderDiagnostics.record(diagnosticKind, MapDiagnosticEvent.MARKER_FAILURE)
                         } else retryRemoteStyle()
                     },
                color = Color(0xEE07111D), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            ) {
                Text(
                    when {
                        markerUnavailable -> "Live arrow unavailable · retry"
                        routeOnlyReady && online -> "Route only · retry map"
                        routeOnlyReady -> "Offline · route only"
                        !online -> "Offline · cached roads"
                        else -> "Incomplete map · retry"
                    },
                    color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    maxLines = 2
                )
            }
        }
        if (!styleLoaded || !receivedFrame) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = Color(0xDD07111D),
                shape = CircleShape
            ) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    if (styleError == null) {
                        CircularProgressIndicator(color = accent, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    } else {
                        Text(
                            text = styleError ?: "Map unavailable",
                            color = Color.White
                        )
                    }
                }
            }
            if (styleError != null && (online || routeOnlyReady || mapLibreMap == null || styleLoaded)) {
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(top = 76.dp).clickable { retryRemoteStyle() },
                    color = accent.copy(alpha = 0.18f),
                    shape = CircleShape,
                    contentColor = Color.White
                ) {
                    Text(
                        text = "Retry map",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}


/**
 * OpenFreeMap exposes OSM building polygons in the "building" vector source-layer.
 * Extrusion heights are only available where OSM contributors supplied building data.
 */

/** Preserve provider widths/filters/labels; adjust only known transportation line families.
 * Do not recolor waterways, boundaries, railways, route or position overlays.
 */
private fun improveDarkRoadContrast(style: Style) {
    style.layers.filterIsInstance<BackgroundLayer>().forEach { it.setProperties(backgroundColor("#000000")) }
    style.layers.filterIsInstance<LineLayer>().forEach { layer ->
        val id = layer.id.lowercase()
        val color = when (id) {
            "highway_motorway_inner" -> "#C1CED6"
            "highway_major_inner" -> "#98AAB5"
            "highway_minor" -> "#697C88"
            "highway_major_subtle", "highway_motorway_subtle" -> "#657984"
            "highway_major_casing", "highway_motorway_casing" -> "#34434C"
            else -> if (id.startsWith("road_") && !id.contains("pier") && !id.contains("path") &&
                !id.contains("rail") && !id.contains("casing")) "#758995" else return@forEach
        }
        layer.setProperties(lineColor(color), lineOpacity(1f))
    }
}

/** Only alter known road-name text layers; keep provider zoom, collision and shield rules. */
private fun improveDarkRoadLabels(style: Style) {
    style.layers.filterIsInstance<SymbolLayer>().forEach { layer ->
        val id = layer.id.lowercase()
        val roadName = (id.contains("road") || id.contains("highway") || id.contains("street")) &&
            (id.contains("name") || id.contains("label")) && !id.contains("shield") && !id.contains("ref")
        if (roadName) runCatching {
            layer.setProperties(
                org.maplibre.android.style.layers.PropertyFactory.textColor("#F0F5F7"),
                org.maplibre.android.style.layers.PropertyFactory.textHaloColor("#080D12"),
                org.maplibre.android.style.layers.PropertyFactory.textHaloWidth(1.7f),
                org.maplibre.android.style.layers.PropertyFactory.textSize(if (id == "highway_name_motorway") 14f else 13f))
        }
    }
}

private fun applyLumaNavWireframe(style: Style, ambient: Boolean) {
    val hasBackgroundLayer = style.layers.any { it is BackgroundLayer }
    if (!hasBackgroundLayer) {
        style.addLayerAt(
            BackgroundLayer("lumanav-wireframe-background").withProperties(backgroundColor("#000000")),
            0
        )
    }
    style.layers.forEach { layer ->
        when (layer) {
            is BackgroundLayer -> layer.setProperties(backgroundColor("#000000"))
            is FillLayer -> layer.setProperties(fillOpacity(0f))
            is RasterLayer -> layer.setProperties(visibility(Property.NONE))
            is SymbolLayer -> if (layer.id != "lumanav-bearing-layer") layer.setProperties(visibility(Property.NONE))
            is LineLayer -> if (layer.id != ROUTE_LAYER_ID && layer.id != ROUTE_GLOW_LAYER_ID && layer.id != REFERENCE_LAYER_ID) {
                val road = RoadDisplayPolicy.wireframe(layer.id, ambient)
                if (road == null) layer.setProperties(visibility(Property.NONE))
                else layer.setProperties(
                    lineColor(road.color), lineOpacity(road.opacity), lineWidth(road.width),
                    lineBlur(0f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)
                )
            }
            is FillExtrusionLayer -> layer.setProperties(visibility(Property.NONE))
        }
    }
}

private fun addLumaNav3DBuildings(style: Style) {
    if (style.getLayer("lumanav-buildings-3d") != null) return
    if (style.getSource("openmaptiles") == null) return

    val buildings = FillExtrusionLayer("lumanav-buildings-3d", "openmaptiles").apply {
        sourceLayer = "building"
        minZoom = 15f
        setProperties(
            fillExtrusionColor("#26384B"),
            fillExtrusionHeight(Expression.get("render_height")),
            fillExtrusionBase(Expression.get("render_min_height")),
            fillExtrusionOpacity(0.88f)
        )
    }
    style.addLayer(buildings)
}

private fun emptyFeatureCollection(): FeatureCollection =
    FeatureCollection.fromFeatures(emptyArray<Feature>())

private fun Color.toHexColor(): String =
    String.format("#%06X", 0xFFFFFF and toArgb())
