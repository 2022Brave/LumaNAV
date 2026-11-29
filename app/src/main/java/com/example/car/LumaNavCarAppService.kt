package com.example.car

import android.content.Intent
import android.net.Uri
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import androidx.car.app.CarAppService
import com.example.LumaNavApplication
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.model.Template
import androidx.car.app.model.SearchTemplate
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.TimeZone

/** Queue car navigation intents even when the car screen has not been created yet. */
private fun enqueueCarNavigationIntent(intent: Intent) {
    if (intent.action == CarContext.ACTION_NAVIGATE ||
        intent.action == Intent.ACTION_VIEW ||
        intent.action == Intent.ACTION_SEND
    ) {
        CarNavigationBridge.requestNavigationIntent(
            intent.dataString ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        )
    }
}


/**
 * Android Auto entry point. Navigation logic and location tracking remain phone-owned;
 * the car host receives driver-optimized templates and standardized trip metadata.
 */
class LumaNavCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(this)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = LumaNavCarSession()
}

private class LumaNavCarSession : Session() {
    private var homeScreen: LumaNavCarHomeScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        ensureNavigationRuntime()
        enqueueCarNavigationIntent(intent)
        return LumaNavCarHomeScreen(carContext).also {
            homeScreen = it
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ensureNavigationRuntime()
        enqueueCarNavigationIntent(intent)
    }

    private fun ensureNavigationRuntime() {
        (carContext.applicationContext as LumaNavApplication).navigationViewModel
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        super.onCarConfigurationChanged(newConfiguration)
        homeScreen?.onCarConfigurationChanged()
    }
}

/** Live phone-navigation status plus Android Auto cluster/HUD trip synchronization. */
private class LumaNavCarHomeScreen(carContext: CarContext) : Screen(carContext) {
    private val navigationManager = carContext.getCarService(NavigationManager::class.java)
    private val mapRenderer = CarMapSurfaceRenderer(carContext, lifecycle)
    private val voiceGuidance = CarNavigationVoiceGuidance(carContext)
    private var hostNavigationStarted = false
    private var autoDriveEnabled = false
    private var simulationCompleted = false
    private var simulationJob: Job? = null
    private var latestSnapshot = CarNavigationBridge.snapshot.value
    private var simulationIndex = 0
    private var showSearchScreen = false

    init {
        navigationManager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() {
                voiceGuidance.stop()
                stopAutoDrive()
                CarNavigationBridge.requestStopNavigation()
            }

            override fun onAutoDriveEnabled() {
                autoDriveEnabled = true
                simulationCompleted = false
                startAutoDriveWhenRouteReady()
            }
        })

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                stopAutoDrive()
                voiceGuidance.release()
                CarNavigationNotificationController.clear(carContext)
            }
        })

        lifecycleScope.launch {
            CarNavigationBridge.snapshot.collect { state ->
                // Keep the simulation's source snapshot current. Without this assignment,
                // Auto Drive starts against the empty constructor snapshot and never sees
                // a route that arrives later.
                latestSnapshot = state
                if (autoDriveEnabled && !simulationCompleted) {
                    startAutoDriveWhenRouteReady()
                }
                mapRenderer.update(state)
                syncNavigationManager(state)
                CarNavigationNotificationController.update(carContext, state)
                voiceGuidance.onNavigationSnapshot(state)
                invalidate()
            }
        }
    }

    private fun startAutoDriveWhenRouteReady() {
        if (simulationCompleted || simulationJob?.isActive == true) return
        val route = latestSnapshot.routePoints
        if (!latestSnapshot.isNavigating || route.size < 2) return
        simulationIndex = 0
        simulationJob = lifecycleScope.launch {
            while (autoDriveEnabled && latestSnapshot.isNavigating) {
                val points = latestSnapshot.routePoints
                if (points.size < 2) break
                simulationIndex = (simulationIndex + 1).coerceAtMost(points.lastIndex)
                val simulated = simulatedSnapshot(latestSnapshot)
                mapRenderer.update(simulated)
                syncNavigationManager(simulated)
                CarNavigationNotificationController.update(carContext, simulated)
                voiceGuidance.onNavigationSnapshot(simulated)
                invalidate()
                if (simulationIndex >= points.lastIndex) break
                delay(1_500L)
            }
            simulationCompleted = true
            simulationJob = null
        }
    }

    private fun simulatedSnapshot(state: CarNavigationSnapshot): CarNavigationSnapshot {
        if (!autoDriveEnabled || !state.isNavigating || state.routePoints.size < 2) return state
        val points = state.routePoints
        val index = simulationIndex.coerceIn(0, points.lastIndex)
        val position = points[index]
        val previous = points[(index - 1).coerceAtLeast(0)]
        val heading = bearingDegrees(previous.first, previous.second, position.first, position.second)
        return state.copy(
            currentLocation = position,
            gpsAvailable = true,
            headingDegrees = heading,
            locationLabel = "Android Auto simulation"
        )
    }

    private fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val a = Math.toRadians(lat1)
        val b = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = kotlin.math.sin(dLon) * kotlin.math.cos(b)
        val x = kotlin.math.cos(a) * kotlin.math.sin(b) -
            kotlin.math.sin(a) * kotlin.math.cos(b) * kotlin.math.cos(dLon)
        return ((Math.toDegrees(kotlin.math.atan2(y, x)) + 360.0) % 360.0).toInt()
    }

    private fun stopAutoDrive() {
        autoDriveEnabled = false
        simulationCompleted = false
        simulationJob?.cancel()
        simulationJob = null
        simulationIndex = 0
    }

    fun onCarConfigurationChanged() {
        mapRenderer.onCarConfigurationChanged()
        invalidate()
    }

    private fun syncNavigationManager(state: CarNavigationSnapshot) {
        if (!state.isNavigating) {
            if (hostNavigationStarted) {
                runCatching { navigationManager.navigationEnded() }
                hostNavigationStarted = false
            }
            return
        }

        if (!hostNavigationStarted) {
            runCatching { navigationManager.navigationStarted() }
                .onSuccess { hostNavigationStarted = true }
                .onFailure { return }
        }

        val distanceKm = state.remainingDistanceKm
        val minutes = state.remainingMinutes
        val destinationName = state.destinationName
        if (destinationName.isBlank() || distanceKm <= 0f || minutes <= 0) return

        val arrivalTimeMillis = System.currentTimeMillis() + minutes * 60_000L
        val estimate = TravelEstimate.Builder(
            Distance.create(distanceKm.toDouble(), Distance.UNIT_KILOMETERS_P1),
            DateTimeWithZone.create(arrivalTimeMillis, TimeZone.getDefault())
        )
            .setRemainingTimeSeconds(minutes * 60L)
            .build()

        val trip = Trip.Builder()
            .addDestination(Destination.Builder().setName(destinationName).build(), estimate)
            .build()
        runCatching { navigationManager.updateTrip(trip) }
    }

    override fun onGetTemplate(): Template {
        val state = CarNavigationBridge.snapshot.value
        CarNavigationNotificationController.update(carContext, state)
        if (showSearchScreen || !state.isNavigating) return buildSearchTemplate(state)

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Search")
                    .setOnClickListener {
                        showSearchScreen = true
                        invalidate()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Stop")
                    .setOnClickListener { CarNavigationBridge.requestStopNavigation() }
                    .build()
            )
            .build()

        val builder = NavigationTemplate.Builder()
            .setActionStrip(actionStrip)

        if (carContext.carAppApiLevel >= 2) {
            builder.setMapActionStrip(
                ActionStrip.Builder().addAction(Action.PAN).build()
            )
        }

        if (state.isNavigating) {
            val turnDistance = parseTurnDistance(state.nextTurnDistance)
            if (turnDistance != null && state.nextTurnInstruction.isNotBlank()) {
                val maneuverType = maneuverTypeForInstruction(state.nextTurnInstruction)
                val stepBuilder = Step.Builder(state.nextTurnInstruction)
                if (maneuverType != Maneuver.TYPE_UNKNOWN) {
                    stepBuilder.setManeuver(Maneuver.Builder(maneuverType).build())
                }
                if (state.nextTurnRoad.isNotBlank()) stepBuilder.setRoad(state.nextTurnRoad)
                builder.setNavigationInfo(
                    RoutingInfo.Builder()
                        .setCurrentStep(stepBuilder.build(), turnDistance)
                        .build()
                )
            }
        }

        if (state.isNavigating && state.remainingDistanceKm > 0f && state.remainingMinutes > 0) {
            val arrivalTimeMillis = System.currentTimeMillis() + state.remainingMinutes * 60_000L
            val estimate = TravelEstimate.Builder(
                Distance.create(state.remainingDistanceKm.toDouble(), Distance.UNIT_KILOMETERS_P1),
                DateTimeWithZone.create(arrivalTimeMillis, TimeZone.getDefault())
            )
                .setRemainingTimeSeconds(state.remainingMinutes * 60L)
                .build()
            builder.setDestinationTravelEstimate(estimate)
        }

        return builder.build()
    }

    private fun buildSearchTemplate(state: CarNavigationSnapshot): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) = Unit

            override fun onSearchSubmitted(searchText: String) {
                val query = searchText.trim()
                if (query.isEmpty()) return
                showSearchScreen = false
                val destinationUri = Uri.parse("geo:0,0?q=${Uri.encode(query)}")
                CarNavigationBridge.requestNavigationIntent(destinationUri.toString())
                invalidate()
            }
        }
        val builder = SearchTemplate.Builder(callback)
            .setSearchHint("Search destination")
            .setHeaderAction(Action.APP_ICON)
            .setShowKeyboardByDefault(false)

        if (state.isNavigating) {
            builder.setActionStrip(
                ActionStrip.Builder()
                    .addAction(
                        Action.Builder()
                            .setTitle("Resume")
                            .setOnClickListener {
                                showSearchScreen = false
                                invalidate()
                            }
                            .build()
                    )
                    .build()
            )
        }
        return builder.build()
    }

    private fun maneuverTypeForInstruction(instruction: String): Int {
        val text = instruction.lowercase(Locale.ROOT).replace('-', ' ').replace('_', ' ').trim()
        return when {
            "u turn" in text || "uturn" in text -> Maneuver.TYPE_U_TURN_LEFT
            "roundabout" in text && ("exit" in text || "leave" in text) -> Maneuver.TYPE_ROUNDABOUT_EXIT_CCW
            "roundabout" in text -> Maneuver.TYPE_ROUNDABOUT_ENTER_CCW
            "sharp left" in text -> Maneuver.TYPE_TURN_SHARP_LEFT
            "sharp right" in text -> Maneuver.TYPE_TURN_SHARP_RIGHT
            "slight left" in text -> Maneuver.TYPE_TURN_SLIGHT_LEFT
            "slight right" in text -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
            "keep left" in text || "bear left" in text -> Maneuver.TYPE_KEEP_LEFT
            "keep right" in text || "bear right" in text -> Maneuver.TYPE_KEEP_RIGHT
            "fork left" in text -> Maneuver.TYPE_FORK_LEFT
            "fork right" in text -> Maneuver.TYPE_FORK_RIGHT
            "merge left" in text -> Maneuver.TYPE_MERGE_LEFT
            "merge right" in text -> Maneuver.TYPE_MERGE_RIGHT
            "exit left" in text || "off ramp left" in text -> Maneuver.TYPE_OFF_RAMP_NORMAL_LEFT
            "exit right" in text || "off ramp right" in text -> Maneuver.TYPE_OFF_RAMP_NORMAL_RIGHT
            "turn left" in text || "left onto" in text || text.startsWith("left") -> Maneuver.TYPE_TURN_NORMAL_LEFT
            "turn right" in text || "right onto" in text || text.startsWith("right") -> Maneuver.TYPE_TURN_NORMAL_RIGHT
            "straight" in text || "continue" in text || "head" in text -> Maneuver.TYPE_STRAIGHT
            "arrive" in text || "destination" in text -> Maneuver.TYPE_DESTINATION
            else -> Maneuver.TYPE_UNKNOWN
        }
    }

    private fun parseTurnDistance(label: String): Distance? {
        val amount = Regex("""\d+(?:[.,]\d+)?""")
            .find(label)?.value?.replace(',', '.')?.toDoubleOrNull() ?: return null
        val unit = if (label.contains("km", ignoreCase = true)) {
            Distance.UNIT_KILOMETERS_P1
        } else {
            Distance.UNIT_METERS
        }
        return Distance.create(amount, unit)
    }
}
