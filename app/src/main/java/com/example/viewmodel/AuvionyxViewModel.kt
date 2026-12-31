package com.example.viewmodel

import android.app.Application
import com.example.core.performance.PerformanceProfile
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.GoogleMapsLiveNavigation
import com.example.core.LiveGoogleMapsSyncBridge
import com.example.data.ai.AuvionyxAiRepository
import com.example.data.ai.ParsedNaturalVoiceIntent
import com.example.data.maps.DestinationSearchRepository
import com.example.data.maps.OffRouteGuard
import com.example.data.maps.RouteMatcher
import com.example.data.maps.PreparedRoute
import com.example.data.maps.JourneyCheckpoint
import com.example.data.maps.JourneyCheckpointStore
import com.example.data.maps.JourneyPhase
import com.example.data.maps.RouteRetryPolicy
import com.example.data.maps.NavigationProgressTracker
import com.example.data.maps.isTrustedNavigationFix
import android.os.SystemClock
import com.example.data.media.MediaSessionBridge
import com.example.data.media.MediaSessionBridgeStatus
import com.example.data.model.AodStyle
import com.example.data.model.AutomotiveThemePreset
import com.example.data.model.AuvionyxModule
import com.example.data.model.AuvionyxSampleData
import com.example.data.model.DashboardSplitRatio
import com.example.data.model.DestinationCandidate
import com.example.data.model.DestinationSearchOutcome
import com.example.data.model.HudConfig
import com.example.data.model.HudLayoutMode
import com.example.data.model.MapPlaceMarker
import com.example.data.model.MediaAppSource
import com.example.data.model.MediaTrack
import com.example.data.model.RouteAlternative
import com.example.data.model.SavedPlace
import com.example.data.model.ServiceAvailabilityState
import com.example.data.model.TrafficIncident
import com.example.data.model.TrafficSeverity
import com.example.data.model.VehicleTelemetry
import com.example.data.preferences.AuvionyxPreferencesRepository
import com.example.data.preferences.AuvionyxSettingsState
import com.example.data.sensor.GpsReadingPolicy
import com.example.data.sensor.TelemetryProvider
import com.example.data.trip.TripLogger
import com.example.data.trip.TripRecord
import com.example.data.voice.AuvionyxVoiceEngine
import com.example.data.voice.NativeVoiceBridgeStatus
import com.example.data.voice.ParsedVoiceCommand
import com.example.data.voice.PendingDestinationConfirmation
import com.example.data.voice.VoiceCommandAction
import com.example.data.voice.VoiceCommandCategory
import com.example.data.voice.VoiceCommandOutcome
import com.example.data.voice.VoiceCommandParser
import com.example.data.voice.VoiceEngineCallbacks
import com.example.data.voice.VoiceUiState
import com.example.data.voice.VoiceVisualState
import com.example.ui.theme.ElectricCyan
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private const val DEFAULT_ACCENT_ARGB = -16721419 // 0xFF00D9F5 (Electric Cyan)

data class MediaPlayerState(
    val tracks: List<MediaTrack> = AuvionyxSampleData.tracks,
    val currentTrackIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = false,
    val favoriteIds: Set<String> = emptySet(),
    val selectedSource: MediaAppSource = MediaAppSource.SPOTIFY,
    val activeSessionSource: MediaAppSource = MediaAppSource.LASTWAVE,
    val bridgeStatus: MediaSessionBridgeStatus = MediaSessionBridgeStatus(),
    val volumePercent: Int = 68,
    val isExternalSessionActive: Boolean = false,
    val externalTitle: String? = null,
    val externalArtist: String? = null,
    val externalAlbum: String? = null,
    val externalDurationSec: Int? = null,
    val externalPositionSec: Int? = null,
    val externalAppLabel: String? = null,
    val externalArtwork: Bitmap? = null,
    val externalAccentArgb: Int = DEFAULT_ACCENT_ARGB,
    val userStartedLocalPlayback: Boolean = false,
    val externalSessionToken: android.media.session.MediaSession.Token? = null,
    val externalMediaId: String? = null,
    val externalQueueItemId: Long? = null,
    val externalCanSeek: Boolean = false
) {
    val currentTrack: MediaTrack
        get() = if (isExternalSessionActive && !externalTitle.isNullOrBlank()) {
            MediaTrack(
                id = "external_live",
                title = externalTitle,
                artist = externalArtist.orEmpty().ifBlank { activeSessionSource.label },
                album = externalAlbum.orEmpty(),
                durationSec = (externalDurationSec ?: 1).coerceAtLeast(1),
                source = activeSessionSource,
                adaptiveColor = androidx.compose.ui.graphics.Color(externalAccentArgb),
                artVariant = 0
            )
        } else if (userStartedLocalPlayback) {
            tracks.getOrElse(currentTrackIndex) { tracks.first() }
        } else {
            MediaTrack(
                id = "idle_none",
                title = "No Active Media",
                artist = if (bridgeStatus.hasNotificationListenerAccess) {
                    "Play music in any media app"
                } else {
                    "Enable notification access to connect your player"
                },
                album = "",
                durationSec = 1,
                source = activeSessionSource,
                adaptiveColor = ElectricCyan,
                artVariant = 0
            )
        }

    val hasCockpitMedia: Boolean
        get() = isExternalSessionActive || userStartedLocalPlayback

    val effectivePositionSec: Int
        get() = if (isExternalSessionActive) externalPositionSec ?: 0 else positionSec

    val hasKnownMediaPosition: Boolean
        get() = if (isExternalSessionActive) externalPositionSec != null else userStartedLocalPlayback

    val canSeekMedia: Boolean
        get() = if (isExternalSessionActive) externalCanSeek else userStartedLocalPlayback
}

/**
 * Pure media transport helper verifying playback actions operate on the active MediaSession
 * without ever mutating the user's separately selected source tab/filter.
 */
object MediaPlaybackReducer {
    fun nextTrack(state: MediaPlayerState): MediaPlayerState {
        val nextIdx = if (state.isShuffle && state.tracks.size > 1) {
            (state.currentTrackIndex + 2) % state.tracks.size
        } else {
            (state.currentTrackIndex + 1) % state.tracks.size
        }
        return state.copy(
            currentTrackIndex = nextIdx,
            positionSec = 0,
            userStartedLocalPlayback = true,
            activeSessionSource = state.tracks[nextIdx].source
            // selectedSource is intentionally preserved
        )
    }

    fun previousTrack(state: MediaPlayerState): MediaPlayerState {
        return if (state.positionSec > 5) {
            state.copy(positionSec = 0)
        } else {
            val prevIdx = if (state.currentTrackIndex - 1 < 0) {
                state.tracks.lastIndex
            } else {
                state.currentTrackIndex - 1
            }
            state.copy(
                currentTrackIndex = prevIdx,
                positionSec = 0,
                userStartedLocalPlayback = true,
                activeSessionSource = state.tracks[prevIdx].source
                // selectedSource is intentionally preserved
            )
        }
    }

    fun selectTrack(state: MediaPlayerState, index: Int): MediaPlayerState {
        val safe = index.coerceIn(0, state.tracks.lastIndex)
        return state.copy(
            currentTrackIndex = safe,
            positionSec = 0,
            isPlaying = true,
            userStartedLocalPlayback = true,
            isExternalSessionActive = false,
            activeSessionSource = state.tracks[safe].source
            // selectedSource is intentionally preserved
        )
    }

    fun selectSource(state: MediaPlayerState, source: MediaAppSource): MediaPlayerState {
        return state.copy(selectedSource = source)
    }
}

data class MapsAndPulseState(
    val destinationQuery: String = "",
    val destinationSearchState: ServiceAvailabilityState? = null,
    val destinationSearchMessage: String? = null,
    val destinationCandidates: List<DestinationCandidate> = emptyList(),
    val savedPlaces: List<SavedPlace> = emptyList(),
    val confirmedDestination: DestinationCandidate? = null,
    val routes: List<RouteAlternative> = emptyList(),
    val markers: List<MapPlaceMarker> = emptyList(),
    val selectedMarkerId: String? = null,
    val incidents: List<TrafficIncident> = emptyList(),
    val isNavigating: Boolean = false,
    val isExternalGoogleMapsSyncActive: Boolean = false,
    val navigationSourceLabel: String? = null,
    val currentLatLon: Pair<Double, Double>? = null,
    val destinationLatLon: Pair<Double, Double>? = null,
    val routePolylineGeo: List<Pair<Double, Double>> = emptyList(),
    val gpsServiceState: ServiceAvailabilityState = ServiceAvailabilityState.PERMISSION_DENIED,
    val mapsServiceState: ServiceAvailabilityState = ServiceAvailabilityState.API_UNAVAILABLE,
    val hasArrived: Boolean = false,
    val resumeDestination: DestinationCandidate? = null,
    val isPitStopSearch: Boolean = false,
    val awaitingJourneyResume: Boolean = false,
    val routeRequested: Boolean = false,
    val routeOffline: Boolean = false,
    // Route geometry and accepted geometric progress are published together.
    val routeProgressFraction: Double = 0.0,
    // Place lookup feedback is independent of route calculation/arrival status.
    val destinationLookupMessage: String? = null
)

data class PermissionsSnapshot(
    val locationGranted: Boolean = false,
    val audioGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false
)

class AuvionyxViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = AuvionyxPreferencesRepository(application)
    private val aiRepo = AuvionyxAiRepository()
    private val telemetryProvider = TelemetryProvider(application)
    private val destinationSearchRepo = DestinationSearchRepository(application)
    private val offRouteGuard = OffRouteGuard()
    private val routeRejoinEvidence = com.example.data.maps.RouteRejoinEvidence()
    private var navigationProgress: NavigationProgressTracker? = null
    private var preparedRoute: PreparedRoute? = null
    private var roadLimits: com.example.data.maps.RoadLimitPolicy.Coverage? = null
    private var roadStructureWindow: com.example.data.maps.RoadLimitPolicy.Window? = null
    private var roadStructures: List<com.example.data.maps.RoadStructurePolicy.Segment?>? = null
    private var roadLimitJob: Job? = null
    private var lastLimitRequestAt: Long? = null
    private var lastLimitAttempt: com.example.data.maps.RoadLimitPolicy.Window? = null
    private var limitAttemptCount = 0
    private var limitAttemptSucceeded = false
    private var limitRoute: com.example.data.maps.LiveDrivingRoute? = null

    private fun clearRoadLimits() {
        roadLimitJob?.cancel()
        roadLimitJob = null
        roadLimits = null
        roadStructureWindow = null
        roadStructures = null
        limitRoute = null
        lastLimitAttempt = null
        limitAttemptCount = 0
        limitAttemptSucceeded = false
        _telemetry.update { it.copy(speedLimitKmh = null) }
    }

    private fun loadRoadLimits(route: com.example.data.maps.LiveDrivingRoute, geometry: PreparedRoute) {
        clearRoadLimits()
        if (route.routingProvider == "Valhalla" && preparedRoute === geometry) limitRoute = route
    }

    private fun maybeLoadRoadLimits(match: com.example.data.maps.RouteMatch, accuracy: Float?, now: Long) {
        val route = limitRoute ?: return
        val geometry = preparedRoute ?: return
        if (accuracy == null || accuracy !in 0f..10f || match.distanceToRouteMeters !in 0.0..8.0 ||
            roadLimitJob?.isActive == true) return
        val finalVertex = route.polylinePoints.lastIndex
        fun hasBothAttributes(): Boolean =
            roadLimits?.window?.coversAhead(match.segmentIndex, finalVertex) == true &&
                roadStructureWindow?.coversAhead(match.segmentIndex, finalVertex) == true
        // Structure and limit coverage are independent. A structure-only reply must
        // not suppress the one permitted retry for missing tagged speed limits.
        if (hasBothAttributes()) return
        if (lastLimitRequestAt?.let { now - it < 60_000L } == true) return
        val window = com.example.data.maps.RoadLimitPolicy.window(geometry, route.polylinePoints.size, match.segmentIndex) ?: return
        if (!destinationSearchRepo.isNetworkOnline()) return
        val sameRegion = lastLimitAttempt?.let {
            kotlin.math.abs(window.firstVertex - it.firstVertex) < 12 &&
                kotlin.math.abs(window.lastVertex - it.lastVertex) <= 12
        } == true
        if (sameRegion && !com.example.data.maps.RoadLimitPolicy.canRetryRegion(
                limitAttemptCount, limitAttemptSucceeded, lastLimitRequestAt, now)) return
        if (!sameRegion) limitAttemptCount = 0
        limitAttemptCount++
        limitAttemptSucceeded = false
        lastLimitAttempt = window
        lastLimitRequestAt = now
        roadLimitJob = viewModelScope.launch {
            val attributes = destinationSearchRepo.fetchRoadAttributes(
                route.polylinePoints.subList(window.firstVertex, window.lastVertex + 1))
            if (isActive && preparedRoute === geometry && limitRoute === route &&
                _mapsPulse.value.isNavigating && !_mapsPulse.value.isExternalGoogleMapsSyncActive &&
                attributes != null) {
                val size = window.lastVertex - window.firstVertex
                // Keep prior exact-shape evidence if a partial response supplies only
                // the other attribute; each lookup still checks its own window.
                attributes.limits?.takeIf { it.size == size }?.let {
                    roadLimits = com.example.data.maps.RoadLimitPolicy.Coverage(window, it)
                }
                attributes.structures?.takeIf { it.size == size }?.let {
                    roadStructures = it
                    roadStructureWindow = window
                }
                limitAttemptSucceeded = hasBothAttributes()
            }
        }
    }
    private var routeOffer: com.example.data.maps.RouteChoiceOffer? = null
    private var lastTrustedFixElapsed: Long? = null
    private val routeRetry = RouteRetryPolicy()
    private val journeyStore = JourneyCheckpointStore(application)
    private var pendingCheckpoint: JourneyCheckpoint? = journeyStore.read()
    private var retryExistingRoute = false
    private var externalSyncLossJob: Job? = null
    private val mediaSessionBridge = MediaSessionBridge(application)
    private val tripLogger = TripLogger(application)
    private var previousModule = AuvionyxModule.DRIVE

    val settings: StateFlow<AuvionyxSettingsState> = prefsRepo.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AuvionyxSettingsState()
        )

    private val _showBootSplash = MutableStateFlow(true)
    val showBootSplash: StateFlow<Boolean> = _showBootSplash.asStateFlow()

    private val _activeModule = MutableStateFlow(AuvionyxModule.DRIVE)
    val activeModule: StateFlow<AuvionyxModule> = _activeModule.asStateFlow()

    private val _mediaState = MutableStateFlow(
        MediaPlayerState(bridgeStatus = mediaSessionBridge.getBridgeStatus())
    )
    val mediaState: StateFlow<MediaPlayerState> = _mediaState.asStateFlow()

    private val _telemetry = MutableStateFlow(VehicleTelemetry())
    val telemetry: StateFlow<VehicleTelemetry> = _telemetry.asStateFlow()

    private val _tripHistory = MutableStateFlow(tripLogger.snapshot().history)
    val tripHistory: StateFlow<List<TripRecord>> = _tripHistory.asStateFlow()

    private val _mapsPulse = MutableStateFlow(MapsAndPulseState())
    val mapsPulse: StateFlow<MapsAndPulseState> = _mapsPulse.asStateFlow()

    /** Future Android Auto host adapter: caller reads current authoritative state on main.
     * No second routing engine, background service or persisted coordinates. */
    internal fun projectionSnapshot(nowElapsed: Long = SystemClock.elapsedRealtime()):
        com.example.core.cockpit.CarProjectionSnapshot {
        val map = _mapsPulse.value
        val t = _telemetry.value
        return com.example.core.cockpit.CarProjectionPolicy.snapshot(
            map.isNavigating, map.isExternalGoogleMapsSyncActive, map.navigationSourceLabel,
            map.currentLatLon, lastTrustedFixElapsed, nowElapsed, t, map.routePolylineGeo,
             map.routeProgressFraction)
            .copy(destinationName = map.confirmedDestination?.name?.takeIf {
                map.isNavigating && !map.isExternalGoogleMapsSyncActive })
    }

    internal fun canSearchFromHost(): Boolean = com.example.navigation.google.GoogleNavigationLease.isUnowned() &&
        stoppedWithTrustedFix(SystemClock.elapsedRealtime())

    /** Separate read-only host lookup. Does not auto-confirm a single match or change phone route. */
    internal suspend fun searchFromHost(query: String): List<DestinationCandidate> {
        if (!canSearchFromHost() || query.isBlank() || query.length > 160) return emptyList()
        val location = _mapsPulse.value.currentLatLon ?: return emptyList()
        val outcome = destinationSearchRepo.searchDestination(query.trim(), location.first, location.second)
        return if (canSearchFromHost() && outcome is DestinationSearchOutcome.Matches)
            outcome.candidates.filter { JourneyCheckpoint.isValidDestination(it) }.take(5) else emptyList()
    }

    internal fun confirmFromHost(candidate: DestinationCandidate): Boolean {
        if (!canSearchFromHost() || !JourneyCheckpoint.isValidDestination(candidate)) return false
        confirmDestinationCandidate(candidate)
        return true
    }

    private val _permissions = MutableStateFlow(
        PermissionsSnapshot(
            locationGranted = telemetryProvider.hasLocationPermission(),
            audioGranted = telemetryProvider.hasAudioPermission(),
            notificationAccessGranted = LiveGoogleMapsSyncBridge.isNotificationAccessEnabled(application)
        )
    )
    val permissions: StateFlow<PermissionsSnapshot> = _permissions.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private val voiceEngine = AuvionyxVoiceEngine(
        context = application,
        callbacks = object : VoiceEngineCallbacks {
            override fun onPartialTranscript(text: String) {
                _voiceState.update {
                    it.copy(
                        visualState = VoiceVisualState.LISTENING,
                        partialTranscript = text,
                        errorTitle = null,
                        errorDetail = null,
                        errorServiceState = null,
                        needsAudioPermission = false
                    )
                }
            }

            override fun onRmsChanged(normalizedLevel: Float) {
                _voiceState.update { it.copy(rmsNormalized = normalizedLevel) }
            }

            override fun onFinalTranscript(text: String) {
                executeVoiceUtterance(text)
            }

            override fun onRecognitionError(
                title: String,
                detail: String,
                serviceState: ServiceAvailabilityState,
                missingPermission: Boolean
            ) {
                _voiceState.update {
                    it.copy(
                        visualState = VoiceVisualState.ERROR,
                        errorTitle = title,
                        errorDetail = detail,
                        errorServiceState = serviceState,
                        needsAudioPermission = missingPermission,
                        rmsNormalized = 0.15f
                    )
                }
            }

            override fun onTtsStatusChanged(ready: Boolean) {
                _voiceState.update {
                    it.copy(bridgeStatus = it.bridgeStatus.copy(textToSpeechReady = ready))
                }
            }
        }
    )

    private var gpsJob: Job? = null
    // Track permission precision as well as the job: upgrading from approximate
    // to precise location must re-register providers, but ordinary resumes must not.
    private var gpsPermissionMode = 0
    private var voiceJob: Job? = null
    private var routeJob: Job? = null
    private var suggestionJob: Job? = null
    private val destinationLookupGate = DestinationLookupGate()
    private var lastReverseGeocodeLatLon: Pair<Double, Double>? = null
    private var lastWeatherFetchMs: Long = 0L

    init {
        restoreJourneyOffer()
        observeLiveGoogleMapsNotifications()
        startMediaTicker()
        refreshPermissionsAndGps()
        viewModelScope.launch {
            prefsRepo.savedPlacesFlow.collect { saved ->
                _mapsPulse.update { it.copy(savedPlaces = saved) }
            }
        }
    }

    private fun restoreJourneyOffer() {
        val saved = pendingCheckpoint ?: return
        _mapsPulse.update { it.copy(
            confirmedDestination = saved.destination,
            destinationLatLon = saved.destination.latitude!! to saved.destination.longitude!!,
            destinationQuery = saved.destination.name,
            resumeDestination = saved.resumeDestination,
            hasArrived = saved.phase == JourneyPhase.PIT_STOP_REACHED,
            awaitingJourneyResume = true,
            routeRequested = false,
            navigationSourceLabel = "Saved journey",
            destinationSearchMessage = "Journey recovered · resume when ready"
        ) }
        _telemetry.update { it.copy(destinationLabel = saved.destination.name, nextTurnRoad = saved.destination.name,
            nextTurnInstruction = "Saved journey · waiting for confirmation", nextTurnDistanceLabel = "--",
            etaTimeLabel = "--:--", remainingMinutes = 0, remainingDistanceKm = 0f, journeyProgress = 0f) }
    }

    private fun saveJourney(phase: JourneyPhase) {
        val state = _mapsPulse.value
        val destination = state.confirmedDestination ?: return
        val checkpoint = JourneyCheckpoint(destination, state.resumeDestination, phase, System.currentTimeMillis())
        pendingCheckpoint = checkpoint
        if (!journeyStore.write(checkpoint)) {
            android.util.Log.w("LumaNAVJourney", "Journey checkpoint could not be written")
        }
    }

    private fun discardJourney() {
        pendingCheckpoint = null
        if (!journeyStore.clear()) android.util.Log.w("LumaNAVJourney", "Journey checkpoint could not be cleared")
    }

    fun finishBootSplash() {
        _showBootSplash.value = false
    }

    fun navigateTo(module: AuvionyxModule) {
        val current = _activeModule.value
        if (current != module) previousModule = current
        _activeModule.value = module
    }

    fun navigateToPreviousModule() {
        val target = previousModule.takeIf { it != AuvionyxModule.HUD && it != AuvionyxModule.AOD }
            ?: AuvionyxModule.DRIVE
        previousModule = AuvionyxModule.DRIVE
        _activeModule.value = target
    }

    fun deleteTrip(id: String) {
        _tripHistory.value = tripLogger.deleteTrip(id)
    }

    fun clearTripHistory() {
        _tripHistory.value = tripLogger.clearHistory()
    }

    private fun observeLiveGoogleMapsNotifications() {
        viewModelScope.launch {
            LiveGoogleMapsSyncBridge.activeNavigation.collect { liveNav ->
                if (LiveGoogleMapsSyncBridge.isNotificationAccessEnabled(getApplication<Application>()))
                    applyGoogleMapsLiveNavigation(liveNav)
                else finishExternalNavigation()
            }
        }
        viewModelScope.launch {
            LiveGoogleMapsSyncBridge.mediaUpdatePulse.collect {
                syncExternalMediaSnapshot()
            }
        }
    }

    private fun applyGoogleMapsLiveNavigation(liveNav: GoogleMapsLiveNavigation?) {
        // Embedded SDK owns guidance, not the notification-derived external bridge.
        if (!com.example.navigation.google.GoogleNavigationLease.isUnowned()) return
        val currentRoute = _mapsPulse.value
        // Explicit third-party turn notifications take precedence over native guidance.
        // A summary-only notification cannot interrupt a native journey. The stored
        // native journey remains available for explicit resumption when sync ends.
        if (liveNav != null && !currentRoute.isExternalGoogleMapsSyncActive &&
            currentRoute.routeRequested && currentRoute.confirmedDestination != null && !currentRoute.hasArrived &&
            liveNav.turnInstruction == "Waiting for instruction") return
        if (liveNav != null) {
            clearRouteOffer()
            externalSyncLossJob?.cancel()
            externalSyncLossJob = null
            if (!_mapsPulse.value.isExternalGoogleMapsSyncActive) {
                cancelDestinationLookup()
                _mapsPulse.update { it.clearPlaceLookup() }
                routeJob?.cancel()
                routeJob = null
                navigationProgress = null
                preparedRoute = null
                clearRoadLimits()
                offRouteGuard.reset()
            }
            _telemetry.update { current ->
                current.copy(
                    speedLimitKmh = null,
                    nextTurnDistanceLabel = liveNav.nextTurnDistanceLabel,
                    nextTurnRoad = liveNav.headline,
                    nextTurnInstruction = liveNav.turnInstruction,
                    nextTurnLanes = emptyList(),
                    remainingMinutes = liveNav.remainingMinutes ?: 0,
                    remainingDistanceKm = liveNav.remainingDistanceKm ?: 0f,
                    etaTimeLabel = liveNav.etaTimeLabel ?: "--:--",
                    destinationLabel = "",
                    journeyProgress = 0f
                )
            }
            _mapsPulse.update { state ->
                state.copy(
                    isNavigating = true,
                    isExternalGoogleMapsSyncActive = true,
                    routePolylineGeo = emptyList(), routeProgressFraction = 0.0,
                    hasArrived = false,
                    routeRequested = false,
                    routeOffline = false,
                    navigationSourceLabel = "${liveNav.providerLabel} Sync",
                    mapsServiceState = ServiceAvailabilityState.LIVE,
                    routes = emptyList(),
                    destinationSearchMessage = liveNav.remainingSummary.takeIf { it.isNotBlank() }
                )
            }
        } else if (_mapsPulse.value.isExternalGoogleMapsSyncActive) {
            // Notification replacement or listener reconnect can briefly produce null.
            // Never keep the old arrow/ETA during that gap, and never auto-start native routing.
            if (externalSyncLossJob?.isActive == true) return
            _mapsPulse.update { it.copy(navigationSourceLabel = "External sync interrupted",
                destinationSearchMessage = "Waiting for navigation app · no live guidance") }
            _telemetry.update { it.copy(nextTurnDistanceLabel = "--", nextTurnRoad = "",
                nextTurnInstruction = "Waiting for navigation app", nextTurnLanes = emptyList(),
                remainingMinutes = 0, remainingDistanceKm = 0f, etaTimeLabel = "--:--", journeyProgress = 0f) }
            externalSyncLossJob = viewModelScope.launch {
                delay(15_000L)
                if (LiveGoogleMapsSyncBridge.activeNavigation.value == null) finishExternalNavigation()
                externalSyncLossJob = null
            }
        }
    }

    private fun finishExternalNavigation() {
        if (!_mapsPulse.value.isExternalGoogleMapsSyncActive) return
        cancelDestinationLookup()
        _mapsPulse.update { state ->
            state.clearPlaceLookup().copy(isExternalGoogleMapsSyncActive = false, isNavigating = false,
                navigationSourceLabel = null, routes = emptyList(), routePolylineGeo = emptyList(), routeProgressFraction = 0.0,
                confirmedDestination = null, destinationLatLon = null, destinationQuery = "",
                resumeDestination = null, hasArrived = false, routeRequested = false,
                awaitingJourneyResume = false, routeOffline = false,
                destinationSearchMessage = "External guidance ended")
        }
        _telemetry.update { it.copy(nextTurnDistanceLabel = "--", nextTurnRoad = "No Active Route",
            nextTurnInstruction = "Set a destination in Maps", destinationLabel = "", nextTurnLanes = emptyList(),
            remainingMinutes = 0, remainingDistanceKm = 0f, etaTimeLabel = "--:--", journeyProgress = 0f) }
        // A previous native journey can be resumed explicitly, not silently.
        restoreJourneyOffer()
    }

    private fun syncExternalMediaSnapshot(): Boolean {
        val snap = mediaSessionBridge.getExternalMediaSnapshot()
        // Reuse the same session snapshot; avoid two binder scans and mismatched owners.
        val status = mediaSessionBridge.getBridgeStatus(useDisplayedSnapshot = true)
        if (snap != null) {
            _mediaState.update { state ->
                state.copy(
                    isPlaying = snap.isPlaying,
                    positionSec = snap.positionSec,
                    activeSessionSource = snap.source,
                    bridgeStatus = status.copy(activeControllerPackage = snap.packageName),
                    isExternalSessionActive = true,
                    userStartedLocalPlayback = false,
                    externalTitle = snap.title,
                    externalArtist = snap.artist,
                    externalAlbum = snap.album,
                    externalDurationSec = snap.durationSec,
                    externalPositionSec = snap.positionSec.takeIf { snap.positionKnown },
                    externalSessionToken = snap.sessionToken,
                    externalMediaId = snap.mediaId,
                    externalQueueItemId = snap.queueItemId,
                    externalCanSeek = snap.canSeek,
                    externalAppLabel = snap.appLabel,
                    externalArtwork = snap.artwork,
                    externalAccentArgb = snap.artworkAccentArgb
                )
            }
        } else {
            _mediaState.update { state ->
                state.copy(
                    bridgeStatus = status,
                    isExternalSessionActive = false,
                    activeSessionSource = if (state.isExternalSessionActive) MediaAppSource.LOCAL_PLAYER else state.activeSessionSource,
                    isPlaying = if (state.isExternalSessionActive) false else state.isPlaying,
                    externalTitle = null,
                    externalArtist = null,
                    externalAlbum = null,
                    externalDurationSec = null,
                    externalPositionSec = null,
                    externalSessionToken = null,
                    externalMediaId = null,
                    externalQueueItemId = null,
                    externalCanSeek = false,
                    externalAppLabel = null,
                    externalArtwork = null,
                    externalAccentArgb = DEFAULT_ACCENT_ARGB
                )
            }
        }
        return snap != null
    }

    fun handleExternalMapsIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND) return

        val dataStr = intent.dataString
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val parsed = DestinationSearchRepository.parseExternalMapsIntent(dataStr, sharedText) ?: return

        if (parsed.latitude != null && parsed.longitude != null) {
            val candidate = DestinationCandidate(
                id = "intent_${parsed.latitude}_${parsed.longitude}",
                name = parsed.queryLabel,
                addressSummary = String.format(Locale.US, "%.4f, %.4f", parsed.latitude, parsed.longitude),
                latitude = parsed.latitude,
                longitude = parsed.longitude,
                category = "Google Maps Target",
                isDemo = false
            )
            confirmDestinationCandidate(candidate)
        } else if (parsed.queryLabel.isNotBlank()) {
            performRealDestinationSearch(
                query = parsed.queryLabel,
                action = VoiceCommandAction.NAVIGATE_TO,
                recognizedPhrase = parsed.queryLabel,
                usedGemini = false
            )
        }
    }

    internal fun suspendLocationWhenNotAuthorized() {
        if (com.example.car.PhoneNavigationOwner.locationAuthorized()) return
        gpsJob?.cancel()
        gpsJob = null
        gpsPermissionMode = 0
        clearRouteOffer()
        lastTrustedFixElapsed = null
        lastReverseGeocodeLatLon = null
        offRouteGuard.reset()
        routeRejoinEvidence.reset()
        navigationProgress?.invalidateFix()
        tripLogger.invalidateFix()
        _telemetry.update { it.copy(isLiveGpsActive = false, isLocationFallback = true,
            reliableSpeed = false, speedFixElapsedMillis = -1L, hasLiveTravelBearing = false, lastTravelBearingDegrees = null,
            speedKmh = 0, gpsAccuracyMeters = null, altitudeMeters = null,
            speedLimitKmh = null, nextTurnLanes = emptyList(),
            currentLocationLabel = "Open LumaNAV on phone to enable live GPS") }
        clearNativeGuidanceWhileAwaitingGps()
        _mapsPulse.update { it.copy(gpsServiceState = ServiceAvailabilityState.API_UNAVAILABLE) }
    }

    private fun clearNativeGuidanceWhileAwaitingGps() {
        if (_mapsPulse.value.isNavigating && !_mapsPulse.value.isExternalGoogleMapsSyncActive) {
            _telemetry.update { it.copy(nextTurnDistanceLabel = "--", nextTurnRoad = "",
                nextTurnInstruction = "Waiting for GPS fix", remainingDistanceKm = 0f,
                remainingMinutes = 0, etaTimeLabel = "--:--", nextTurnLanes = emptyList(), speedLimitKmh = null) }
        }
    }

    fun refreshPermissionsAndGps() {
        val app = getApplication<Application>()
        val locGranted = telemetryProvider.hasLocationPermission()
        val audGranted = telemetryProvider.hasAudioPermission()
        val notifGranted = LiveGoogleMapsSyncBridge.isNotificationAccessEnabled(app)
        val speechAvailable = voiceEngine.isSpeechRecognitionAvailable()
        val geocoderAvailable = destinationSearchRepo.isGeocoderAvailable()
        val networkOnline = destinationSearchRepo.isNetworkOnline()
        _permissions.value = PermissionsSnapshot(
            locationGranted = locGranted,
            audioGranted = audGranted,
            notificationAccessGranted = notifGranted
        )
        syncExternalMediaSnapshot()
        val bridge = _mediaState.value.bridgeStatus
        if (notifGranted) com.example.core.AuvionyxNotificationListener.requestReconnectIfNeeded(app)
        if (notifGranted) applyGoogleMapsLiveNavigation(LiveGoogleMapsSyncBridge.activeNavigation.value)
        else {
            externalSyncLossJob?.cancel()
            externalSyncLossJob = null
            finishExternalNavigation()
        }

        val speechState = when {
            !audGranted -> ServiceAvailabilityState.PERMISSION_DENIED
            !speechAvailable -> ServiceAvailabilityState.API_UNAVAILABLE
            else -> ServiceAvailabilityState.LIVE
        }
        val locState = if (locGranted) ServiceAvailabilityState.LIVE else ServiceAvailabilityState.PERMISSION_DENIED

        _mapsPulse.update {
            val hasLiveMaps = it.isExternalGoogleMapsSyncActive ||
                it.routePolylineGeo.isNotEmpty() ||
                (locGranted && _telemetry.value.isLiveGpsActive)
            it.copy(
                gpsServiceState = if (locGranted) {
                    if (_telemetry.value.isLiveGpsActive) ServiceAvailabilityState.LIVE else ServiceAvailabilityState.API_UNAVAILABLE
                } else {
                    ServiceAvailabilityState.PERMISSION_DENIED
                },
                mapsServiceState = when {
                    hasLiveMaps -> ServiceAvailabilityState.LIVE
                    !networkOnline -> ServiceAvailabilityState.OFFLINE
                    else -> ServiceAvailabilityState.API_UNAVAILABLE
                }
            )
        }

        _voiceState.update { state ->
            state.copy(
                needsAudioPermission = if (audGranted) false else state.needsAudioPermission,
                bridgeStatus = NativeVoiceBridgeStatus(
                    speechServiceState = speechState,
                    speechRecognizerAvailable = speechAvailable,
                    recordAudioGranted = audGranted,
                    textToSpeechReady = voiceEngine.isTtsReady(),
                    mediaSessionState = bridge.serviceState,
                    locationServiceState = locState,
                    geocoderAvailable = geocoderAvailable,
                    networkOnline = networkOnline,
                    googleMapsConfigured = notifGranted || networkOnline,
                    wakeWordSupported = false
                )
            )
        }

        val locationAuthorized = com.example.car.PhoneNavigationOwner.locationAuthorized()
        val permissionMode = when {
            app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED -> 2
            locGranted -> 1
            else -> 0
        }
        // Permission/media refresh is also called on resume, from Settings, and by
        // the host owner. Keep an already-authorized subscription and its watchdog.
        if (locationAuthorized && permissionMode != 0 &&
            gpsPermissionMode == permissionMode && gpsJob?.isActive == true) return
        gpsJob?.cancel()
        gpsJob = null
        gpsPermissionMode = 0
        clearRouteOffer()
        lastTrustedFixElapsed = null
        offRouteGuard.reset()
        navigationProgress?.invalidateFix()
        tripLogger.invalidateFix()
        lastReverseGeocodeLatLon = null
        _telemetry.update { it.copy(isLiveGpsActive = false, isLocationFallback = true, reliableSpeed = false,
            speedFixElapsedMillis = -1L, hasLiveTravelBearing = false, lastTravelBearingDegrees = null, speedKmh = 0, gpsAccuracyMeters = null, altitudeMeters = null, nextTurnLanes = emptyList(),
            currentLocationLabel = when {
                !locGranted -> "Location Permission Required"
                !locationAuthorized -> "Open LumaNAV on phone to enable live GPS"
                else -> "GPS pending"
            }) }
        clearNativeGuidanceWhileAwaitingGps()
        _mapsPulse.update { it.copy(gpsServiceState = if (locGranted) ServiceAvailabilityState.API_UNAVAILABLE
            else ServiceAvailabilityState.PERMISSION_DENIED) }
        if (locGranted && locationAuthorized) {
            gpsPermissionMode = permissionMode
            gpsJob = viewModelScope.launch {
                telemetryProvider.observeGpsLocation().collect { reading ->
                    if (reading != null) {
                        // Recheck age at consumption; a delayed callback is not a new fix.
                        val fixAgeMillis = SystemClock.elapsedRealtime() - reading.fixElapsedMillis
                        val isFreshLiveFix = reading.fixElapsedMillis >= 0L && GpsReadingPolicy.isFreshLiveFix(
                            isLastKnown = reading.isLastKnown,
                            ageMillis = fixAgeMillis
                        )
                        val latLon = reading.latitude to reading.longitude
                        _telemetry.update { current ->
                            val hasTravelBearing = isTrustedNavigationFix(isFreshLiveFix, fixAgeMillis, reading.accuracyMeters) &&
                                reading.reliableSpeed && reading.hasBearing && reading.speedKmh >= 5
                            val stableHeading = if (hasTravelBearing && !current.hasLiveTravelBearing) reading.bearingDeg.mod(360)
                            else if (hasTravelBearing) {
                                GpsReadingPolicy.stabilizedHeading(
                                    previousDegrees = current.headingDegrees,
                                    targetDegrees = reading.bearingDeg,
                                    speedKmh = reading.speedKmh
                                )
                            } else {
                                current.headingDegrees
                            }
                            current.copy(
                                speedKmh = if (isFreshLiveFix) reading.speedKmh else 0,
                                reliableSpeed = isFreshLiveFix && reading.reliableSpeed,
                                speedFixElapsedMillis = if (isFreshLiveFix && reading.reliableSpeed) reading.fixElapsedMillis else -1L,
                                hasLiveTravelBearing = hasTravelBearing,
                                lastTravelBearingDegrees = if (hasTravelBearing) stableHeading else current.lastTravelBearingDegrees,
                                headingDegrees = stableHeading,
                                headingCardinal = bearingToCardinal(stableHeading),
                                gpsAccuracyMeters = reading.accuracyMeters,
                                isLiveGpsActive = isFreshLiveFix,
                                isLocationFallback = !isFreshLiveFix,
                                currentLocationLabel = when {
                                    !isFreshLiveFix -> "GPS pending"
                                    !isTrustedNavigationFix(isFreshLiveFix, fixAgeMillis, reading.accuracyMeters) -> "Weak GPS"
                                    else -> current.currentLocationLabel
                                }
                            )
                        }
                        val tripSnapshot = tripLogger.onLocation(
                            speedKmh = if (isFreshLiveFix) reading.speedKmh else 0,
                            latitude = reading.latitude,
                            longitude = reading.longitude,
                            isFreshLiveFix = isFreshLiveFix,
                            reliableSpeed = reading.reliableSpeed,
                            fixElapsedMillis = reading.fixElapsedMillis
                        )
                        _tripHistory.value = tripSnapshot.history
                        _telemetry.update { current ->
                            current.copy(
                                altitudeMeters = reading.altitudeMeters?.toFloat(),
                                tripDistanceKm = tripSnapshot.distanceKm,
                                tripDurationSeconds = tripSnapshot.durationSeconds,
                                tripAverageSpeedKmh = tripSnapshot.averageSpeedKmh,
                                tripTopSpeedKmh = tripSnapshot.topSpeedKmh,
                                isTripActive = tripSnapshot.isActive
                            )
                        }
                        val trusted = isTrustedNavigationFix(isFreshLiveFix, fixAgeMillis, reading.accuracyMeters)
                        if (trusted && lastTrustedFixElapsed == null) lastReverseGeocodeLatLon = null
                        lastTrustedFixElapsed = if (trusted) reading.fixElapsedMillis else null
                        _mapsPulse.update { state ->
                            state.copy(
                                currentLatLon = if (trusted || state.currentLatLon == null) latLon else state.currentLatLon,
                                gpsServiceState = if (isFreshLiveFix) ServiceAvailabilityState.LIVE else ServiceAvailabilityState.API_UNAVAILABLE,
                                mapsServiceState = if (state.routePolylineGeo.isNotEmpty() || state.isExternalGoogleMapsSyncActive || destinationSearchRepo.isNetworkOnline())
                                    ServiceAvailabilityState.LIVE else state.mapsServiceState
                            )
                        }
                        routeOffer?.let { offer ->
                            if (!trusted || !reading.reliableSpeed || reading.speedKmh != 0 ||
                                !offer.canSelect(latLon, SystemClock.elapsedRealtime(), settings.value.routingPreferences))
                                clearRouteOffer()
                        }
                        val routeState = _mapsPulse.value
                        // Progress, arrival and reroute evidence must reflect the actual sample time.
                        val now = reading.fixElapsedMillis
                        val tracker = navigationProgress
                        val match = if (trusted && routeState.isNavigating && !routeState.isExternalGoogleMapsSyncActive)
                            preparedRoute?.match(reading.latitude, reading.longitude, tracker?.progressFraction, tracker?.matchWindow(now, reading.speedKmh.takeIf { reading.reliableSpeed }, reading.accuracyMeters),
                                reading.bearingDeg.mod(360).takeIf { reading.hasBearing && reading.reliableSpeed && reading.speedKmh >= 12 &&
                                    (reading.accuracyMeters ?: Float.MAX_VALUE) <= 15f },
                                horizontalAccuracyMeters = reading.accuracyMeters)
                        else null
                        if (match != null && tracker?.isNewObservation(now) != false) {
                            val endpoint = routeState.routePolylineGeo.lastOrNull()
                            val distanceToEnd = endpoint?.let {
                                DestinationSearchRepository.distanceMeters(reading.latitude, reading.longitude, it.first, it.second)
                            } ?: Double.POSITIVE_INFINITY
                            val directionConflict = com.example.data.maps.RouteDirectionEvidence.contradicts(
                                match, reading.accuracyMeters, reading.speedKmh.takeIf { reading.reliableSpeed },
                                tracker?.directionClearanceMeters(match))
                            // Strong contrary heading must not advance maneuvers, ETA or arrival.
                            val guidance = tracker?.update(match, reading.accuracyMeters, distanceToEnd, now, directionConflict,
                                speedKmh = reading.speedKmh.takeIf { reading.reliableSpeed })
                            if (guidance != null) {
                                if (!guidance.arrived) maybeLoadRoadLimits(match, reading.accuracyMeters, SystemClock.elapsedRealtime())
                                val minutes = guidance.remainingMinutes
                                val instruction = guidance.maneuver?.instruction ?: "Continue to destination"
                                val structureHint = if (!guidance.arrived && guidance.maneuver != null &&
                                    !instruction.contains("flyover", true) && !instruction.contains("bridge", true)) {
                                    val window = roadStructureWindow
                                    val structures = roadStructures
                                    val geometry = preparedRoute
                                    val providerMeters = limitRoute?.distanceKm?.toDouble()?.times(1000.0)
                                    if (window != null && structures != null && geometry != null &&
                                        providerMeters != null && providerMeters > 0.0)
                                        com.example.data.maps.RoadStructurePolicy.hint(window, structures, geometry,
                                            match, reading.accuracyMeters,
                                            guidance.distanceToManeuver * geometry.lengthMeters / providerMeters)
                                    else null
                                } else null
                                val followingHint = guidance.followingManeuver?.let { following ->
                                    guidance.gapToFollowingMeters?.let { gap ->
                                        "then in ${DestinationSearchRepository.formatDistanceMeters(gap)} · ${following.instruction}"
                                    }
                                }
                                // Same accepted progress that drives maneuver/ETA; no raw GPS trim.
                                _mapsPulse.update { state ->
                                    state.copy(routeProgressFraction = if (guidance.arrived) 1.0 else guidance.fraction)
                                }
                                _telemetry.update { t -> t.copy(
                                    speedLimitKmh = roadLimits?.current(
                                        match, reading.accuracyMeters, guidance.arrived,
                                        guidance.distanceToManeuver.takeIf { guidance.maneuver != null }),
                                    remainingDistanceKm = (guidance.remainingMeters / 1000.0).toFloat(),
                                    journeyProgress = guidance.fraction.toFloat(),
                                    remainingMinutes = minutes,
                                    etaTimeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(System.currentTimeMillis() + minutes * 60_000L)),
                                    nextTurnDistanceLabel = guidance.maneuver?.let { DestinationSearchRepository.formatDistanceMeters(guidance.distanceToManeuver) } ?: "--",
                                    nextTurnInstruction = listOfNotNull(instruction, structureHint, followingHint).joinToString(" · "),
                                    nextTurnLanes = guidance.maneuver?.lanes.orEmpty().takeIf {
                                        !guidance.arrived && guidance.distanceToManeuver in 0.0..300.0
                                    }.orEmpty(),
                                    nextTurnRoad = guidance.maneuver?.road ?: routeState.confirmedDestination?.name.orEmpty()
                                ) }
                                if (guidance.arrived) {
                                    clearRoadLimits()
                                    routeJob?.cancel()
                                    routeJob = null
                                    offRouteGuard.reset()
                                    val pinDistance = routeState.destinationLatLon?.let {
                                        DestinationSearchRepository.distanceMeters(reading.latitude, reading.longitude, it.first, it.second)
                                    }
                                    val completion = com.example.data.maps.ProviderRouteIntegrity.completion(
                                        pinDistance, routeState.resumeDestination != null)
                                    _mapsPulse.update { it.copy(isNavigating = false, hasArrived = true,
                                        navigationSourceLabel = completion.label, destinationSearchMessage = completion.message) }
                                    _mapsPulse.update { it.copy(routeRequested = false, routeOffline = false) }
                                    retryExistingRoute = false
                                    if (_mapsPulse.value.resumeDestination != null) saveJourney(JourneyPhase.PIT_STOP_REACHED) else discardJourney()
                                    _telemetry.update { it.copy(remainingDistanceKm = 0f, remainingMinutes = 0,
                                        journeyProgress = 1f, nextTurnDistanceLabel = "--", nextTurnInstruction = completion.instruction, nextTurnLanes = emptyList(), etaTimeLabel = "--:--", speedLimitKmh = null) }
                                }
                            }
                            if (guidance == null) _telemetry.update { it.copy(
                                speedLimitKmh = null, nextTurnLanes = emptyList(), nextTurnDistanceLabel = "--",
                                nextTurnInstruction = if (match.ambiguousProgress) com.example.data.maps.RoutePositionStatus.UNCERTAIN
                                    else "Rechecking route position", nextTurnRoad = "",
                                remainingDistanceKm = 0f, remainingMinutes = 0, etaTimeLabel = "--:--") }
                            val rejoined = routeRejoinEvidence.observe(
                                retryExistingRoute && routeJob?.isActive != true &&
                                    guidance != null && !guidance.arrived && !directionConflict &&
                                    com.example.data.maps.RouteRejoinEvidence.hasDirectionalMatch(match,
                                        reading.accuracyMeters, reading.speedKmh.takeIf { reading.reliableSpeed }), now)
                            if (rejoined) {
                                retryExistingRoute = false
                                routeRetry.reset()
                                offRouteGuard.reset()
                                _mapsPulse.update { it.copy(routeOffline = false,
                                    navigationSourceLabel = "LumaNAV · retained route",
                                    destinationSearchMessage = "Rejoined previous route") }
                            }
                            if (_mapsPulse.value.isNavigating && routeJob?.isActive != true &&
                                offRouteGuard.shouldReroute(match.distanceToRouteMeters, reading.accuracyMeters, now,
                                    progressMismatch = directionConflict || (tracker != null && guidance == null),
                                    positionAmbiguous = match.ambiguousProgress)) {
                                retryExistingRoute = true
                                _mapsPulse.update { it.copy(navigationSourceLabel = "Rerouting") }
                                routeState.confirmedDestination?.let { computeOsrmRouteToDestination(it) }
                            }
                        } else if (match == null) {
                            routeRejoinEvidence.reset()
                            offRouteGuard.reset()
                            navigationProgress?.invalidateFix()
                            _telemetry.update { t ->
                                if (routeState.isNavigating && !routeState.isExternalGoogleMapsSyncActive)
                                    t.copy(nextTurnLanes = emptyList(), speedLimitKmh = null,
                                        nextTurnDistanceLabel = "--", nextTurnRoad = "",
                                        nextTurnInstruction = "Waiting for GPS fix", remainingDistanceKm = 0f,
                                        remainingMinutes = 0, etaTimeLabel = "--:--")
                                else t.copy(nextTurnLanes = emptyList(), speedLimitKmh = null)
                            }
                        }
                        if (isFreshLiveFix) {
                            val pendingDestination = _mapsPulse.value.confirmedDestination
                            if (trusted && pendingDestination != null && _mapsPulse.value.routeRequested && !_mapsPulse.value.awaitingJourneyResume && !_mapsPulse.value.isExternalGoogleMapsSyncActive && !_mapsPulse.value.hasArrived && (_mapsPulse.value.routePolylineGeo.size < 2 || retryExistingRoute) && routeJob?.isActive != true) {
                                computeOsrmRouteToDestination(pendingDestination)
                            }
                            maybeReverseGeocodeAndWeather(reading.latitude, reading.longitude)
                        }
                    } else {
                        lastTrustedFixElapsed = null
                        routeRejoinEvidence.reset()
                        clearRouteOffer()
                        offRouteGuard.reset()
                        navigationProgress?.invalidateFix()
                        tripLogger.invalidateFix()
                        lastReverseGeocodeLatLon = null
                        _telemetry.update {
                            it.copy(isLiveGpsActive = false, isLocationFallback = true, speedKmh = 0,
                                reliableSpeed = false, speedFixElapsedMillis = -1L, hasLiveTravelBearing = false, nextTurnLanes = emptyList(), speedLimitKmh = null,
                                gpsAccuracyMeters = null, altitudeMeters = null, currentLocationLabel = "GPS signal lost")
                        }
                        clearNativeGuidanceWhileAwaitingGps()
                        _mapsPulse.update {
                            it.copy(
                                gpsServiceState = ServiceAvailabilityState.API_UNAVAILABLE
                            )
                        }
                    }
                }
            }
        } else {
            _telemetry.update {
                it.copy(
                    isLiveGpsActive = false,
                    isLocationFallback = true,
                    speedKmh = 0,
                    gpsAccuracyMeters = null,
                    currentLocationLabel = if (locGranted) "Open LumaNAV on phone to enable live GPS"
                        else "Location Permission Required"
                )
            }
        }
    }

    private fun maybeReverseGeocodeAndWeather(lat: Double, lon: Double) {
        val last = lastReverseGeocodeLatLon
        val movedEnough = last == null ||
            DestinationSearchRepository.distanceMeters(last.first, last.second, lat, lon) >= 150.0
        if (movedEnough) {
            lastReverseGeocodeLatLon = lat to lon
            viewModelScope.launch {
                val placeName = destinationSearchRepo.reverseGeocodeLocation(lat, lon)
                _telemetry.update { current ->
                    if (!current.isLiveGpsActive || lastReverseGeocodeLatLon != (lat to lon)) current
                    else current.copy(
                        currentLocationLabel = placeName ?: String.format(Locale.US, "%.4f, %.4f", lat, lon)
                    )
                }

            }
        }

        val now = System.currentTimeMillis()
        if (now - lastWeatherFetchMs > 600_000L) { // 10 min cache
            lastWeatherFetchMs = now
            viewModelScope.launch {
                val weather = destinationSearchRepo.fetchCurrentWeather(lat, lon)
                if (weather != null) {
                    _telemetry.update {
                        it.copy(
                            weatherTempC = weather.tempC,
                            weatherCondition = weather.condition,
                            isLiveWeather = true,
                            weatherObservedAtMs = System.currentTimeMillis()
                        )
                    }
                }
            }
        }
    }

    private fun startMediaTicker() {
        viewModelScope.launch {
            var nextListenerCheckMs = 0L
            while (isActive) {
                delay(1000L)
                val now = SystemClock.elapsedRealtime()
                if (now >= nextListenerCheckMs) {
                    nextListenerCheckMs = now + 15_000L
                    val app = getApplication<Application>()
                    val granted = LiveGoogleMapsSyncBridge.isNotificationAccessEnabled(app)
                    _permissions.update { it.copy(notificationAccessGranted = granted) }
                    if (granted) com.example.core.AuvionyxNotificationListener.requestReconnectIfNeeded(app)
                    else if (_mapsPulse.value.isExternalGoogleMapsSyncActive) {
                        externalSyncLossJob?.cancel()
                        externalSyncLossJob = null
                        finishExternalNavigation()
                    }
                }
                // Every path publishes the same selected controller and clears stale
                // artwork/bridge ownership on disappearance. Never rescan to find a
                // different owner between metadata and playback controls.
                if (syncExternalMediaSnapshot()) continue
                _mediaState.update { state ->
                    if (!state.isPlaying || !state.userStartedLocalPlayback) state
                    else {
                        val maxSec = state.currentTrack.durationSec
                        if (state.positionSec + 1 >= maxSec) {
                            if (state.isRepeat) state.copy(positionSec = 0)
                            else MediaPlaybackReducer.nextTrack(state)
                        } else state.copy(positionSec = state.positionSec + 1)
                    }
                }
            }
        }
    }

    private fun publishMediaSession() {
        if (_mediaState.value.isExternalSessionActive) return
        val state = _mediaState.value
        if (!state.userStartedLocalPlayback) return
        mediaSessionBridge.publishLocalSessionState(
            track = state.currentTrack,
            isPlaying = state.isPlaying,
            positionSec = state.positionSec
        )
    }

    // Follow the actual player. Do not start simulated playback from idle.
    private fun mediaCommandUnavailable() {
        val message = if (!mediaSessionBridge.hasNotificationListenerAccess())
            "Enable LumaNAV notification access in Settings"
        else "No responsive media session. Start music in your player."
        Toast.makeText(getApplication<Application>(), message, Toast.LENGTH_SHORT).show()
    }

    fun togglePlayPause() {
        val state = _mediaState.value
        if (!state.userStartedLocalPlayback || state.isExternalSessionActive) {
            if (!mediaSessionBridge.dispatchTransportPlayPause(state.isPlaying)) mediaCommandUnavailable()
            return
        }
        _mediaState.update { it.copy(isPlaying = !state.isPlaying) }
        publishMediaSession()
    }

    private var skipObservationJob: Job? = null

    private fun observeSkipResponse(before: MediaPlayerState, previous: Boolean) {
        skipObservationJob?.cancel()
        if (!before.isExternalSessionActive) return
        skipObservationJob = viewModelScope.launch {
            delay(2_500L)
            val after = _mediaState.value
            if (!after.isExternalSessionActive) return@launch
            fun evidence(state: MediaPlayerState) = com.example.data.media.MediaTrackEvidence(
                state.externalSessionToken, state.externalMediaId, state.externalQueueItemId,
                state.externalTitle?.takeUnless { it == "Media session" }, state.externalArtist,
                state.externalAlbum, state.externalPositionSec
            )
            val result = com.example.data.media.MediaTrackObservation.compare(evidence(before), evidence(after), previous)
            if (result == com.example.data.media.MediaTrackObservation.Result.UNCHANGED) {
                Toast.makeText(getApplication<Application>(),
                    "Player has not reported a track change. Check its queue or skip availability.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun nextTrack() {
        val state = _mediaState.value
        if (!state.userStartedLocalPlayback || state.isExternalSessionActive) {
            if (!mediaSessionBridge.dispatchTransportNext()) mediaCommandUnavailable()
            else observeSkipResponse(state, previous = false)
            return
        }
        _mediaState.update { MediaPlaybackReducer.nextTrack(it) }
        publishMediaSession()
    }

    fun previousTrack() {
        val state = _mediaState.value
        if (!state.userStartedLocalPlayback || state.isExternalSessionActive) {
            if (!mediaSessionBridge.dispatchTransportPrevious()) mediaCommandUnavailable()
            else observeSkipResponse(state, previous = true)
            return
        }
        _mediaState.update { MediaPlaybackReducer.previousTrack(it) }
        publishMediaSession()
    }

    fun selectTrack(index: Int) {
        _mediaState.update { MediaPlaybackReducer.selectTrack(it, index) }
        publishMediaSession()
    }

    fun seekTo(seconds: Int) {
        val state = _mediaState.value
        val duration = if (state.isExternalSessionActive) state.externalDurationSec ?: 0
            else if (state.userStartedLocalPlayback) state.currentTrack.durationSec else 0
        if (duration <= 0 || !state.canSeekMedia) return
        val clamped = seconds.coerceIn(0, duration)
        if (state.isExternalSessionActive) {
            mediaSessionBridge.dispatchSeek(clamped * 1000L)
            // Do not display a seek position until the external player reports it.
            return
        }
        _mediaState.update { it.copy(positionSec = clamped) }
        publishMediaSession()
    }

    fun toggleShuffle() {
        _mediaState.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun toggleRepeat() {
        _mediaState.update { it.copy(isRepeat = !it.isRepeat) }
    }

    fun toggleFavorite(trackId: String) {
        _mediaState.update { state ->
            val updated = if (trackId in state.favoriteIds) {
                state.favoriteIds - trackId
            } else {
                state.favoriteIds + trackId
            }
            state.copy(favoriteIds = updated)
        }
    }

    fun selectMediaSource(source: MediaAppSource) {
        mediaSessionBridge.tryLaunchSourceApp(source)
        val updatedBridge = mediaSessionBridge.getBridgeStatus()
        _mediaState.update { state ->
            MediaPlaybackReducer.selectSource(state, source).copy(
                bridgeStatus = updatedBridge
            )
        }
        viewModelScope.launch {
            prefsRepo.setDefaultMediaSource(source)
        }
    }

    fun setVolume(volumePercent: Int) {
        val clamped = volumePercent.coerceIn(0, 100)
        _mediaState.update { it.copy(volumePercent = clamped) }
        voiceEngine.applySystemMediaVolumePercent(clamped)
    }

    // Maps & Traffic Pulse Controls
    fun selectMarker(marker: MapPlaceMarker) {
        _mapsPulse.update { it.copy(selectedMarkerId = marker.id) }
        if (_mapsPulse.value.isNavigating || _mapsPulse.value.routeRequested) return
        _telemetry.update {
            it.copy(
                nextTurnDistanceLabel = "${marker.distanceKm} km",
                nextTurnRoad = marker.roadName,
                nextTurnInstruction = marker.name,
                remainingMinutes = marker.etaMinutes,
                remainingDistanceKm = marker.distanceKm
            )
        }
    }

    private fun clearRouteOffer() {
        routeOffer = null
        _mapsPulse.update { state -> state.copy(routes = state.routes.filter { it.isSelected }) }
    }

    private fun stoppedWithTrustedFix(now: Long): Boolean {
        val t = _telemetry.value
        return t.isLiveGpsActive && !t.isLocationFallback && t.reliableSpeed && t.speedKmh == 0 &&
            now - t.speedFixElapsedMillis in 0L..5_000L &&
            isTrustedNavigationFix(true, lastTrustedFixElapsed?.let { now - it } ?: Long.MAX_VALUE, t.gpsAccuracyMeters)
    }

    fun selectRoute(routeId: String) {
        if (!com.example.navigation.google.GoogleNavigationLease.isUnowned()) return
        val state = _mapsPulse.value
        if (state.isExternalGoogleMapsSyncActive || state.hasArrived || !state.isNavigating ||
            routeJob?.isActive == true || state.routes.none { it.id == routeId && !it.isSelected }) return
        val offer = routeOffer ?: return
        val now = SystemClock.elapsedRealtime()
        val current = state.currentLatLon
        if (!stoppedWithTrustedFix(now) || current == null ||
            !offer.canSelect(current, now, settings.value.routingPreferences) ||
            (navigationProgress?.progressFraction ?: 1.0) * (preparedRoute?.lengthMeters ?: 0.0) > 50.0) {
            clearRouteOffer()
            return
        }
        val selected = offer.routes[routeId] ?: return
        val geometry = RouteMatcher.prepare(selected.polylinePoints) ?: return
        preparedRoute = geometry
        navigationProgress = NavigationProgressTracker(selected.distanceKm * 1000.0, selected.durationMinutes, selected.maneuvers, now)
        offRouteGuard.reset()
        retryExistingRoute = false
        _mapsPulse.update { it.copy(routePolylineGeo = selected.polylinePoints, routeProgressFraction = 0.0,
            routes = it.routes.map { card -> card.copy(isSelected = card.id == routeId) },
            navigationSourceLabel = "LumaNAV · ${selected.routingProvider}",
            destinationSearchMessage = listOfNotNull("Selected route · estimated travel time",
                com.example.data.maps.ProviderRouteIntegrity.endpointNotice(selected.polylinePoints, it.destinationLatLon)).joinToString(" · "),
            destinationCandidates = emptyList(), isPitStopSearch = false,
            destinationLookupMessage = null, destinationSearchState = null) }
        val startGuidanceCurrent = com.example.data.maps.RouteResponseFreshness.canUseStartGuidance(
            true, DestinationSearchRepository.distanceMeters(offer.origin.first, offer.origin.second, current.first, current.second),
            geometry.match(current.first, current.second)?.distanceToRouteMeters, _telemetry.value.gpsAccuracyMeters)
        _telemetry.update { it.copy(nextTurnDistanceLabel = if (startGuidanceCurrent) selected.nextTurnDistanceLabel else "--",
            nextTurnRoad = if (startGuidanceCurrent) selected.nextTurnRoad else "",
            nextTurnInstruction = if (startGuidanceCurrent) selected.nextTurnInstruction else "Matching current route position",
            nextTurnLanes = emptyList(), speedLimitKmh = null, remainingDistanceKm = if (startGuidanceCurrent) selected.distanceKm else 0f,
            remainingMinutes = if (startGuidanceCurrent) selected.durationMinutes else 0,
            etaTimeLabel = if (startGuidanceCurrent) SimpleDateFormat("HH:mm", Locale.getDefault()).format(
                Date(System.currentTimeMillis() + selected.durationMinutes * 60_000L)) else "--:--",
            journeyProgress = 0f) }
        loadRoadLimits(selected, geometry)
        cancelDestinationLookup()
    }

    /** Idempotent hand-off: no toggle, no stale route or manoeuvre, no implicit resumption. */
    internal fun pauseNativeGuidance() {
        if (_mapsPulse.value.isExternalGoogleMapsSyncActive) {
            externalSyncLossJob?.cancel()
            externalSyncLossJob = null
            finishExternalNavigation()
        }
        val state = _mapsPulse.value
        if (!state.routeRequested && !state.isNavigating) return
        clearRouteOffer()
        cancelDestinationLookup()
        routeJob?.cancel()
        routeJob = null
        retryExistingRoute = false
        offRouteGuard.reset()
        navigationProgress = null
        preparedRoute = null
        clearRoadLimits()
        _mapsPulse.update { it.copy(isNavigating = false, routeRequested = false,
            routeOffline = false, routePolylineGeo = emptyList(), routeProgressFraction = 0.0,
            routes = emptyList(), navigationSourceLabel = "Guidance paused") }
        _telemetry.update { it.copy(nextTurnDistanceLabel = "--", nextTurnRoad = "",
            nextTurnInstruction = "Guidance paused", nextTurnLanes = emptyList(),
            remainingDistanceKm = 0f, remainingMinutes = 0, etaTimeLabel = "--:--",
            journeyProgress = 0f) }
        saveJourney(JourneyPhase.PAUSED)
    }

    fun toggleNavigation() {
        if (!com.example.navigation.google.GoogleNavigationLease.isUnowned()) return
        val state = _mapsPulse.value
        if (state.isExternalGoogleMapsSyncActive) return
        if (state.hasArrived) {
            state.resumeDestination?.let { confirmDestinationCandidate(it) }
            return
        }
        val destination = state.confirmedDestination ?: return
        if (state.isNavigating || state.routeRequested) {
            pauseNativeGuidance()
        } else {
            routeRetry.reset()
            retryExistingRoute = false
            preparedRoute = null
            clearRoadLimits()
            navigationProgress = null
            _mapsPulse.update { it.copy(isNavigating = false, awaitingJourneyResume = false,
                routeRequested = true, routeOffline = false, routes = emptyList(), routePolylineGeo = emptyList(), routeProgressFraction = 0.0,
                navigationSourceLabel = "Waiting for GPS fix", destinationSearchMessage = "Recalculating journey") }
            _telemetry.update { it.copy(destinationLabel = destination.name, nextTurnRoad = destination.name,
                nextTurnDistanceLabel = "--", nextTurnInstruction = "Waiting for a driving route", nextTurnLanes = emptyList(),
                remainingDistanceKm = 0f, remainingMinutes = 0, etaTimeLabel = "--:--", journeyProgress = 0f) }
            saveJourney(JourneyPhase.ACTIVE)
            computeOsrmRouteToDestination(destination)
        }
    }

    fun saveDestination(candidate: DestinationCandidate) {
        val latitude = candidate.latitude ?: return
        val longitude = candidate.longitude ?: return
        if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
            !longitude.isFinite() || longitude !in -180.0..180.0
        ) return
        viewModelScope.launch {
            prefsRepo.savePlace(
                SavedPlace(
                    id = "saved_${latitude}_${longitude}",
                    name = candidate.name,
                    addressSummary = candidate.addressSummary,
                    latitude = latitude,
                    longitude = longitude,
                    category = candidate.category
                )
            )
        }
    }

    fun removeSavedDestination(id: String) {
        viewModelScope.launch { prefsRepo.removeSavedPlace(id) }
    }

    fun confirmDestinationCandidate(candidate: DestinationCandidate) {
        if (!com.example.navigation.google.GoogleNavigationLease.isUnowned()) return
        if (!JourneyCheckpoint.isValidDestination(candidate)) return
        cancelDestinationLookup()
        clearRouteOffer()
        externalSyncLossJob?.cancel()
        externalSyncLossJob = null
        val previous = _mapsPulse.value
        val resumeDestination = if (previous.isPitStopSearch && previous.isNavigating && !previous.isExternalGoogleMapsSyncActive)
            previous.resumeDestination ?: previous.confirmedDestination else null
        navigationProgress = null
        preparedRoute = null
        clearRoadLimits()
        offRouteGuard.resetForNewJourney()
        routeRejoinEvidence.reset()
        routeRetry.reset()
        retryExistingRoute = false
        // Cancel an in-flight route for the previous destination.
        routeJob?.cancel()
        routeJob = null
        val cLat = candidate.latitude
        val cLon = candidate.longitude

        _mapsPulse.update {
            it.copy(
                confirmedDestination = candidate,
                awaitingJourneyResume = false,
                routeRequested = true,
                routeOffline = false,
                hasArrived = false,
                resumeDestination = resumeDestination,
                isPitStopSearch = false,
                destinationLatLon = if (cLat != null && cLon != null) cLat to cLon else null,
                destinationQuery = candidate.name,
                destinationCandidates = emptyList(),
                destinationSearchState = ServiceAvailabilityState.LIVE,
                destinationLookupMessage = null,
                destinationSearchMessage = candidate.addressSummary,
                isNavigating = false,
                isExternalGoogleMapsSyncActive = false,
                navigationSourceLabel = "Waiting for GPS fix",
                routePolylineGeo = emptyList(), routeProgressFraction = 0.0,
                routes = emptyList(),
                mapsServiceState = ServiceAvailabilityState.LIVE
            )
        }
        _telemetry.update {
            it.copy(
                nextTurnDistanceLabel = "--",
                nextTurnRoad = candidate.name,
                nextTurnInstruction = "Waiting for a driving route", nextTurnLanes = emptyList(),
                destinationLabel = candidate.name,
                remainingDistanceKm = 0f,
                remainingMinutes = 0,
                etaTimeLabel = "--:--",
                journeyProgress = 0f
            )
        }

        saveJourney(JourneyPhase.ACTIVE)
        computeOsrmRouteToDestination(candidate)

        val outcome = VoiceCommandOutcome(
            category = VoiceCommandCategory.NAVIGATION,
            action = VoiceCommandAction.NAVIGATE_TO,
            recognizedPhrase = candidate.name,
            confirmationTitle = "Navigating to ${candidate.name}",
            confirmationDetail = candidate.addressSummary,
            serviceState = ServiceAvailabilityState.LIVE
        )
        _voiceState.update {
            it.copy(
                visualState = VoiceVisualState.COMMAND_RECOGNISED,
                pendingConfirmation = null,
                lastOutcome = outcome,
                errorTitle = null,
                errorDetail = null,
                errorServiceState = null
            )
        }
        if (_voiceState.value.ttsConfirmationsEnabled) {
            voiceEngine.speakConfirmation("Navigating to ${candidate.name}")
        }
        navigateTo(AuvionyxModule.MAPS)
    }

    private fun computeOsrmRouteToDestination(candidate: DestinationCandidate) {
        if (!com.example.navigation.google.GoogleNavigationLease.isUnowned()) return
        val endLat = candidate.latitude
        val endLon = candidate.longitude
        if (endLat == null || endLon == null) {
            _mapsPulse.update { it.copy(isNavigating = false, navigationSourceLabel = "Route unavailable", destinationSearchMessage = "This search result has no usable coordinates. Choose another result.") }
            return
        }
        if (_mapsPulse.value.isExternalGoogleMapsSyncActive || _mapsPulse.value.hasArrived ||
            !_mapsPulse.value.routeRequested || _mapsPulse.value.awaitingJourneyResume || _mapsPulse.value.confirmedDestination != candidate) return
        val currentGeo = _mapsPulse.value.currentLatLon
        if (currentGeo == null || !_telemetry.value.isLiveGpsActive || _telemetry.value.isLocationFallback ||
            !isTrustedNavigationFix(true, lastTrustedFixElapsed?.let { SystemClock.elapsedRealtime() - it } ?: Long.MAX_VALUE, _telemetry.value.gpsAccuracyMeters)) {
            val weak = _telemetry.value.isLiveGpsActive && !_telemetry.value.isLocationFallback
            _mapsPulse.update { it.copy(navigationSourceLabel = if (weak) "Weak GPS · route waiting" else "Waiting for GPS fix",
                destinationSearchMessage = if (weak) "Waiting for a more accurate GPS position before calculating the route." else "Waiting for a fresh GPS fix before calculating your route.") }
            return
        }
        if (routeJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        if (!destinationSearchRepo.isNetworkOnline()) {
            _mapsPulse.update { it.copy(routeOffline = true, navigationSourceLabel = if (it.isNavigating) "Offline · retained route" else "Offline · waiting for connection", destinationSearchMessage = "Internet unavailable. Journey retained; routing resumes when connected.") }
            return
        }
        if (!routeRetry.tryStart(now, reconnected = _mapsPulse.value.routeOffline)) return
        routeJob = viewModelScope.launch {
            val retainingRoute = _mapsPulse.value.isNavigating && _mapsPulse.value.routePolylineGeo.size >= 2
            val preferences = settings.value.routingPreferences
            clearRouteOffer()
            val requestAlternatives = !retainingRoute && stoppedWithTrustedFix(now)
            clearRoadLimits()
            _telemetry.update { it.copy(nextTurnLanes = emptyList()) }
            _mapsPulse.update { it.copy(routeOffline = false, navigationSourceLabel = if (retainingRoute) "Rerouting" else "Calculating route", destinationSearchMessage = "Calculating a driving route…") }
            try {
                val returnedRoutes = destinationSearchRepo.fetchDrivingRoutes(
                    startLat = currentGeo.first, startLon = currentGeo.second,
                    endLat = endLat, endLon = endLon, destinationFallbackName = candidate.name,
                    preferences = preferences, includeAlternatives = requestAlternatives
                )
                val liveRoute = returnedRoutes.firstOrNull()
                if (!isActive || _mapsPulse.value.confirmedDestination != candidate || _mapsPulse.value.isExternalGoogleMapsSyncActive || !_mapsPulse.value.routeRequested) return@launch
                val geometry = liveRoute?.let { RouteMatcher.prepare(it.polylinePoints) }
                if (liveRoute == null || geometry == null) {
                    routeRetry.failed(SystemClock.elapsedRealtime())
                    retryExistingRoute = retainingRoute
                    _mapsPulse.update { it.copy(isNavigating = retainingRoute, routeOffline = !destinationSearchRepo.isNetworkOnline(), navigationSourceLabel = if (retainingRoute) "Reroute unavailable · previous route" else "Route unavailable", mapsServiceState = ServiceAvailabilityState.API_UNAVAILABLE, destinationSearchMessage = if (preferences.hasAvoidance) "No route returned with current preferences. Retry or change Map Preferences; an unrestricted fallback was not requested." else "The routing service did not return a drivable route. Check your internet connection and try again.") }
                    return@launch
                }
                // A slow network response may describe a route from an obsolete
                // origin. Reject it only with a fresh, accurate, substantially moved fix.
                val responsePosition = _mapsPulse.value.currentLatLon
                val responseAge = lastTrustedFixElapsed?.let { SystemClock.elapsedRealtime() - it } ?: Long.MAX_VALUE
                val responseAccuracy = _telemetry.value.gpsAccuracyMeters
                val responseTrusted = responsePosition != null && _telemetry.value.isLiveGpsActive &&
                    !_telemetry.value.isLocationFallback && isTrustedNavigationFix(true, responseAge, responseAccuracy)
                val responseDisplacement = responsePosition?.takeIf { responseTrusted }?.let {
                    DestinationSearchRepository.distanceMeters(currentGeo.first, currentGeo.second, it.first, it.second)
                }
                val responseCrossTrack = responsePosition?.takeIf { responseTrusted }?.let {
                    geometry.match(it.first, it.second)?.distanceToRouteMeters
                }
                if (responseDisplacement != null && com.example.data.maps.RouteResponseFreshness.reject(
                        responseDisplacement, responseCrossTrack, responseAccuracy)) {
                    routeRetry.failed(SystemClock.elapsedRealtime())
                    retryExistingRoute = retainingRoute
                    _mapsPulse.update { it.copy(navigationSourceLabel = "Refreshing route from current position",
                        destinationSearchMessage = "Vehicle moved during route calculation · retrying") }
                    return@launch
                }
                val startGuidanceCurrent = com.example.data.maps.RouteResponseFreshness.canUseStartGuidance(
                    responseTrusted, responseDisplacement, responseCrossTrack, responseAccuracy)
                val waitingForPosition = if (responseTrusted) "Matching current route position" else "Waiting for GPS fix"
                // Both provider parsers return kilometres; magnitude is not a unit indicator.
                val routeDistanceKm = liveRoute.distanceKm
                val offer = com.example.data.maps.RouteChoiceOffer(currentGeo, now, preferences,
                    returnedRoutes.take(3).mapIndexed { index, route -> "native_$index" to route }.toMap())
                val canOffer = requestAlternatives && stoppedWithTrustedFix(SystemClock.elapsedRealtime()) &&
                    _mapsPulse.value.currentLatLon?.let { offer.canSelect(it, SystemClock.elapsedRealtime(), settings.value.routingPreferences) } == true
                routeOffer = offer.takeIf { canOffer && it.routes.size > 1 }
                val cards = (routeOffer?.routes ?: mapOf("native_0" to liveRoute)).entries.mapIndexed { index, entry ->
                    val route = entry.value
                    RouteAlternative(id = entry.key, name = if (index == 0) "Recommended route" else "Alternative $index",
                        viaRoad = route.nextTurnRoad, durationMin = route.durationMinutes, distanceKm = route.distanceKm,
                        etaLabel = route.etaTimeLabel, trafficState = TrafficSeverity.CLEAR, isSelected = index == 0)
                }
                routeRetry.succeeded(SystemClock.elapsedRealtime())
                retryExistingRoute = false
                routeRejoinEvidence.reset()
                preparedRoute = geometry
                navigationProgress = NavigationProgressTracker(liveRoute.distanceKm * 1000.0, liveRoute.durationMinutes, liveRoute.maneuvers, now)
                // A successful new route is new evidence. The provider retry policy
                // still limits subsequent requests; do not retain the old
                // route's separate 45-second reroute cooldown.
                offRouteGuard.resetForNewJourney()
                val routeReadyMessage = if (startGuidanceCurrent)
                    "Route ready · " + routeDistanceKm + " km · " + liveRoute.durationMinutes + " min"
                else "Route ready · guidance follows GPS"
                _mapsPulse.update { it.copy(routePolylineGeo = liveRoute.polylinePoints, routeProgressFraction = 0.0,
                    routes = cards, isNavigating = true, routeOffline = false, mapsServiceState = ServiceAvailabilityState.LIVE,
                    navigationSourceLabel = "LumaNAV · ${liveRoute.routingProvider}",
                    destinationSearchMessage = listOfNotNull(routeReadyMessage,
                        com.example.data.maps.ProviderRouteIntegrity.endpointNotice(liveRoute.polylinePoints, it.destinationLatLon),
                        "Avoidance preferred, not guaranteed".takeIf { preferences.hasAvoidance }).joinToString(" · ")) }
                // A route response may arrive while GPS is suspended, or after driving
                // several junctions. Keep its geometry, but not obsolete instructions or ETA.
                _telemetry.update { it.copy(
                    nextTurnDistanceLabel = if (startGuidanceCurrent) liveRoute.nextTurnDistanceLabel else "--",
                    nextTurnRoad = if (startGuidanceCurrent) liveRoute.nextTurnRoad else "",
                    nextTurnInstruction = if (startGuidanceCurrent) liveRoute.nextTurnInstruction else waitingForPosition,
                    nextTurnLanes = emptyList(), speedLimitKmh = null,
                    remainingDistanceKm = if (startGuidanceCurrent) routeDistanceKm else 0f,
                    remainingMinutes = if (startGuidanceCurrent) liveRoute.durationMinutes else 0,
                    etaTimeLabel = if (startGuidanceCurrent) liveRoute.etaTimeLabel else "--:--", journeyProgress = 0f) }
                loadRoadLimits(liveRoute, geometry)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (isActive && _mapsPulse.value.confirmedDestination == candidate && _mapsPulse.value.routeRequested) {
                    routeRetry.failed(SystemClock.elapsedRealtime())
                    retryExistingRoute = retainingRoute
                    _mapsPulse.update { it.copy(isNavigating = retainingRoute, routeOffline = !destinationSearchRepo.isNetworkOnline(), navigationSourceLabel = "Routing unavailable", destinationSearchMessage = "Journey retained. Retrying when routing is available.") }
                }
            } finally {
                if (routeJob == coroutineContext[Job]) routeJob = null
            }
        }
    }

    fun dismissDestinationConfirmation() {
        _voiceState.update {
            it.copy(
                visualState = VoiceVisualState.IDLE,
                pendingConfirmation = null,
                partialTranscript = ""
            )
        }
    }

    fun clearDestinationSearch() {
        clearRouteOffer()
        routeJob?.cancel()
        routeJob = null
        cancelDestinationLookup()
        discardJourney()
        routeRetry.reset()
        retryExistingRoute = false
        navigationProgress = null
        preparedRoute = null
        clearRoadLimits()
        offRouteGuard.resetForNewJourney()
        routeRejoinEvidence.reset()
        externalSyncLossJob?.cancel()
        externalSyncLossJob = null
        _mapsPulse.update {
            it.copy(
                destinationQuery = "",
                destinationSearchState = null,
                destinationLookupMessage = null,
                destinationSearchMessage = null,
                destinationCandidates = emptyList(),
                confirmedDestination = null,
                awaitingJourneyResume = false,
                routeRequested = false,
                routeOffline = false,
                hasArrived = false,
                resumeDestination = null,
                isPitStopSearch = false,
                destinationLatLon = null,
                routePolylineGeo = emptyList(), routeProgressFraction = 0.0,
                isNavigating = false,
                isExternalGoogleMapsSyncActive = false,
                navigationSourceLabel = null,
                routes = emptyList()
            )
        }
        _telemetry.update {
            it.copy(
                nextTurnDistanceLabel = "--",
                nextTurnRoad = "No Active Route",
                nextTurnInstruction = "Set a destination in Maps or external navigation", nextTurnLanes = emptyList(),
                destinationLabel = "",
                etaTimeLabel = "--:--",
                remainingMinutes = 0,
                remainingDistanceKm = 0f,
                journeyProgress = 0f
            )
        }
    }

    fun reportTrafficIncident(title: String, corridor: String, severity: TrafficSeverity) {
        val delay = when (severity) {
            TrafficSeverity.HIGH -> 14
            TrafficSeverity.SLOW -> 6
            TrafficSeverity.CLEAR -> 0
        }
        val newIncident = TrafficIncident(
            id = "user_${UUID.randomUUID()}",
            title = title.ifBlank { "Driver Hazard Report" },
            corridor = corridor.ifBlank { _telemetry.value.currentLocationLabel },
            delayMinutes = delay,
            severity = severity,
            distanceKm = 0.5f,
            reportedBy = "Driver Report",
            timestampLabel = "Just now",
            isUserReported = true
        )
        _mapsPulse.update { state ->
            state.copy(incidents = listOf(newIncident) + state.incidents)
        }
    }

    // Settings Persistence
    fun setAdaptiveAlbumColors(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAdaptiveAlbumColors(enabled) }
    }

    fun setDaylightHighContrast(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDaylightHighContrast(enabled) }
    }

    fun setAutomaticDayNight(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutomaticDayNight(enabled) }
    }
    fun setNightDimming(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNightDimming(enabled) }
    }
    fun setDrivingFocus(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDrivingFocus(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setReducedMotion(enabled) }
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        viewModelScope.launch { prefsRepo.setPerformanceProfile(profile) }
    }


    fun setDashboardRatio(ratio: DashboardSplitRatio) {
        viewModelScope.launch { prefsRepo.setDashboardRatio(ratio) }
    }

    fun updateHudConfig(config: HudConfig) {
        viewModelScope.launch { prefsRepo.updateHudConfig(config) }
    }

    fun setAodStyle(style: AodStyle) {
        viewModelScope.launch { prefsRepo.setAodStyle(style) }
    }

    fun setMetricUnits(metric: Boolean) {
        viewModelScope.launch { prefsRepo.setMetricUnits(metric) }
    }

    fun setRouteAvoidance(option: com.example.data.maps.RouteAvoidance, enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setRouteAvoidance(option, enabled) }
    }

    fun setTrafficOverlay(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setTrafficOverlay(enabled) }
    }

    fun setSatelliteGrid(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSatelliteGrid(enabled) }
    }

    fun setOptionalCarLauncher(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setOptionalCarLauncher(enabled) }
    }

    fun setAutomotiveThemePreset(preset: AutomotiveThemePreset) {
        viewModelScope.launch { prefsRepo.setAutomotiveThemePreset(preset) }
    }

    fun setOverspeedThreshold(kmh: Int) {
        viewModelScope.launch { prefsRepo.setOverspeedThreshold(kmh) }
    }

    // Auvionyx Voice Control
    fun activateVoiceListening() {
        voiceJob?.cancel()
        refreshPermissionsAndGps()
        _voiceState.update {
            it.copy(
                visualState = VoiceVisualState.LISTENING,
                partialTranscript = "Activating microphone…",
                errorTitle = null,
                errorDetail = null,
                errorServiceState = null
            )
        }
        voiceEngine.startListening()
    }

    fun stopVoiceListening() {
        voiceEngine.stopListening()
        _voiceState.update {
            if (it.visualState == VoiceVisualState.LISTENING) {
                it.copy(visualState = VoiceVisualState.IDLE, partialTranscript = "")
            } else it
        }
    }

    fun resetVoiceStateToIdle() {
        voiceJob?.cancel()
        voiceEngine.cancelListening()
        _voiceState.update {
            it.copy(
                visualState = VoiceVisualState.IDLE,
                partialTranscript = "",
                pendingConfirmation = null,
                errorTitle = null,
                errorDetail = null,
                errorServiceState = null,
                needsAudioPermission = false
            )
        }
    }

    fun setTtsConfirmationsEnabled(enabled: Boolean) {
        _voiceState.update { it.copy(ttsConfirmationsEnabled = enabled) }
    }

    fun setGeminiComplexFallbackEnabled(enabled: Boolean) {
        _voiceState.update { it.copy(geminiComplexFallbackEnabled = enabled) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        if (enabled) {
            _voiceState.update {
                it.copy(
                    wakeWordEnabled = false,
                    visualState = VoiceVisualState.ERROR,
                    errorServiceState = ServiceAvailabilityState.API_UNAVAILABLE,
                    errorTitle = "Wake-Word Requires Native OS Service",
                    errorDetail = "Always-on hotword detection requires Android VoiceInteractionService / DSP integration. Tap the Floating Mic to listen hands-free."
                )
            }
        } else {
            _voiceState.update { it.copy(wakeWordEnabled = false) }
        }
    }

    fun executeVoiceUtterance(utterance: String) {
        val clean = utterance.trim()
        if (clean.isEmpty()) return

        val currentState = _voiceState.value
        if (currentState.visualState == VoiceVisualState.CONFIRMATION_REQUIRED &&
            currentState.pendingConfirmation != null
        ) {
            val replyIdx = VoiceCommandParser.parseConfirmationReply(
                clean,
                currentState.pendingConfirmation.candidates.size
            )
            if (replyIdx == -1) {
                dismissDestinationConfirmation()
                return
            } else if (replyIdx != null) {
                confirmDestinationCandidate(currentState.pendingConfirmation.candidates[replyIdx])
                return
            }
        }

        voiceJob?.cancel()
        _voiceState.update {
            it.copy(
                visualState = VoiceVisualState.PROCESSING,
                partialTranscript = clean,
                pendingConfirmation = null,
                errorTitle = null,
                errorDetail = null,
                errorServiceState = null
            )
        }

        val deterministic = VoiceCommandParser.parseDeterministic(clean)
        if (deterministic != null) {
            routeParsedVoiceCommand(
                command = deterministic,
                recognizedPhrase = clean,
                usedGemini = false
            )
            return
        }

        if (!_voiceState.value.geminiComplexFallbackEnabled) {
            _voiceState.update {
                it.copy(
                    visualState = VoiceVisualState.ERROR,
                    errorServiceState = ServiceAvailabilityState.API_UNAVAILABLE,
                    errorTitle = "Command Not Recognized",
                    errorDetail = "\"$clean\" did not match a direct voice command."
                )
            }
            return
        }

        voiceJob = viewModelScope.launch {
            val tel = _telemetry.value
            val track = _mediaState.value.currentTrack
            val contextSummary = buildString {
                appendLine("Location: ${tel.currentLocationLabel}, Speed: ${tel.speedKmh} km/h, Heading: ${tel.headingCardinal}")
                appendLine("Media: ${track.title} via ${track.source.label}, Volume: ${_mediaState.value.volumePercent}%")
                append("Dashboard Ratio: ${settings.value.dashboardRatio.label}, Active Module: ${_activeModule.value.label}")
            }

            val result = aiRepo.interpretComplexVoiceCommand(clean, contextSummary)
            if (!isActive) return@launch
            result.onSuccess { intent ->
                val mapped = mapNaturalIntentToParsedCommand(intent)
                if (mapped != null) {
                    routeParsedVoiceCommand(
                        command = mapped,
                        recognizedPhrase = clean,
                        usedGemini = true,
                        customConfirmation = intent.confirmationMessage
                    )
                } else {
                    _voiceState.update {
                        it.copy(
                            visualState = VoiceVisualState.ERROR,
                            errorServiceState = ServiceAvailabilityState.API_UNAVAILABLE,
                            errorTitle = "Unsupported Voice Command",
                            errorDetail = intent.confirmationMessage.ifBlank {
                                "Try a Navigation, Media, Vehicle, or Interface command."
                            }
                        )
                    }
                }
            }.onFailure { err ->
                _voiceState.update {
                    it.copy(
                        visualState = VoiceVisualState.ERROR,
                        errorServiceState = ServiceAvailabilityState.API_UNAVAILABLE,
                        errorTitle = "Voice Interpreter Unavailable",
                        errorDetail = err.localizedMessage ?: "Unable to interpret natural-language command."
                    )
                }
            }
        }
    }

    private fun routeParsedVoiceCommand(
        command: ParsedVoiceCommand,
        recognizedPhrase: String,
        usedGemini: Boolean,
        customConfirmation: String? = null
    ) {
        if (command.action == VoiceCommandAction.NAVIGATE_TO ||
            command.action == VoiceCommandAction.FIND_NEARBY ||
            command.action == VoiceCommandAction.SEARCH_RESTAURANTS_OR_FUEL
        ) {
            performRealDestinationSearch(
                query = command.queryOrTarget,
                action = command.action,
                recognizedPhrase = recognizedPhrase,
                usedGemini = usedGemini
            )
            return
        }

        val outcome = applyImmediateVoiceCommand(
            command = command,
            recognizedPhrase = recognizedPhrase,
            usedGemini = usedGemini,
            customConfirmation = customConfirmation
        )
        publishVoiceCommandRecognised(outcome)
    }

    // All phone lookup entry points run on the ViewModel's main dispatcher. A
    // request token also protects against late provider responses for the same query.
    private fun cancelDestinationLookup() {
        destinationLookupGate.invalidate()
        suggestionJob?.cancel()
        voiceJob?.cancel()
        _voiceState.update { state ->
            if (state.pendingConfirmation != null) state.copy(
                visualState = VoiceVisualState.IDLE, pendingConfirmation = null, partialTranscript = "")
            else state
        }
    }

    private fun beginDestinationLookup(query: String): DestinationLookupGate.Request {
        cancelDestinationLookup()
        return destinationLookupGate.begin(query)
    }

    /** Clear only the search field/results. Ending guidance is a separate action. */
    fun clearDestinationQuery() {
        cancelDestinationLookup()
        _mapsPulse.update { it.clearPlaceLookup() }
    }

    fun updateMapsDestinationQuery(query: String) {
        val request = beginDestinationLookup(query)
        _mapsPulse.update { it.clearPlaceLookup().copy(destinationQuery = query) }
        val clean = query.trim()
        if (clean.length < 3) return
        suggestionJob = viewModelScope.launch {
            delay(320L)
            val origin = _mapsPulse.value.currentLatLon
            val outcome = destinationSearchRepo.searchDestination(clean, origin?.first, origin?.second)
            if (!isActive || !destinationLookupGate.accepts(request, _mapsPulse.value.destinationQuery)) return@launch
            when (outcome) {
                is DestinationSearchOutcome.Matches -> _mapsPulse.update {
                    it.copy(destinationCandidates = outcome.candidates, destinationSearchState = outcome.serviceState,
                        destinationLookupMessage = if (outcome.candidates.isEmpty()) "No matching places yet." else "Suggestions · select a destination")
                }
                is DestinationSearchOutcome.Unavailable -> _mapsPulse.update {
                    it.withLookupUnavailable(outcome.serviceState, outcome.reason)
                }
            }
        }
    }

    fun searchDestinationFromMaps(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            clearDestinationQuery()
            _mapsPulse.update {
                it.copy(destinationSearchState = ServiceAvailabilityState.API_UNAVAILABLE,
                    destinationLookupMessage = "Enter a destination to search.")
            }
            return
        }
        performRealDestinationSearch(
            query = clean,
            action = VoiceCommandAction.NAVIGATE_TO,
            recognizedPhrase = clean,
            usedGemini = false
        )
    }

    /**
     * Search a practical stop around the next section of the active route.
     * Results are presented without replacing the current destination or route.
     */
    fun searchPitStop(query: String) {
        val request = beginDestinationLookup(query)
        val state = _mapsPulse.value
        val current = state.currentLatLon
        val now = SystemClock.elapsedRealtime()
        if (current == null || !isTrustedNavigationFix(_telemetry.value.isLiveGpsActive && !_telemetry.value.isLocationFallback,
            lastTrustedFixElapsed?.let { now - it } ?: Long.MAX_VALUE, _telemetry.value.gpsAccuracyMeters)) {
            _mapsPulse.update { it.clearPlaceLookup().copy(destinationQuery = query,
                destinationSearchState = ServiceAvailabilityState.API_UNAVAILABLE,
                destinationLookupMessage = "A fresh GPS fix is needed to search for stops") }
            return
        }
        val corridor = preparedRoute.takeIf { state.isNavigating && !state.isExternalGoogleMapsSyncActive }
        val progress = navigationProgress?.progressFraction ?: 0.0
        val searchCenter = corridor?.let { it.pointAtFraction((progress + 5000.0 / it.lengthMeters).coerceIn(0.0, 1.0)) } ?: current
        _mapsPulse.update { it.clearPlaceLookup().copy(isPitStopSearch = true, destinationQuery = query,
            destinationLookupMessage = if (corridor != null) "Searching near the next 10 km of your route…" else "Searching nearby stops…") }
        voiceJob = viewModelScope.launch {
            val outcome = destinationSearchRepo.searchDestination(query, searchCenter.first, searchCenter.second)
            if (!isActive || !destinationLookupGate.accepts(request, _mapsPulse.value.destinationQuery) || !_mapsPulse.value.isPitStopSearch ||
                _mapsPulse.value.confirmedDestination != state.confirmedDestination ||
                _mapsPulse.value.routePolylineGeo != state.routePolylineGeo) return@launch
            when (outcome) {
                is DestinationSearchOutcome.Matches -> {
                    val ranked = outcome.candidates.mapNotNull { candidate ->
                        val lat = candidate.latitude ?: return@mapNotNull null
                        val lon = candidate.longitude ?: return@mapNotNull null
                        val rank = if (corridor != null)
                            com.example.data.maps.StopCorridor.rank(corridor, progress, lat, lon)
                        else DestinationSearchRepository.distanceMeters(current.first, current.second, lat, lon)
                            .takeIf { it.isFinite() && it <= 5000.0 }
                        rank?.let { candidate to it }
                    }.sortedBy { it.second }.map { it.first }.take(10)
                    _mapsPulse.update { it.copy(destinationSearchState = outcome.serviceState,
                        destinationCandidates = ranked, destinationLookupMessage = if (ranked.isEmpty())
                            "No matching stops found in this area" else "${ranked.size} nearby matches · verify access before selecting") }
                }
                is DestinationSearchOutcome.Unavailable -> _mapsPulse.update {
                    it.withLookupUnavailable(outcome.serviceState, outcome.reason)
                }
            }
        }
    }

    private fun performRealDestinationSearch(
        query: String,
        action: VoiceCommandAction,
        recognizedPhrase: String,
        usedGemini: Boolean
    ) {
        val request = beginDestinationLookup(query)
        val currentGeo = _mapsPulse.value.currentLatLon
        _mapsPulse.update { it.clearPlaceLookup().copy(destinationQuery = query,
            destinationLookupMessage = "Searching OpenStreetMap places for \"$query\"…") }
        voiceJob = viewModelScope.launch {
            val outcome = destinationSearchRepo.searchDestination(query, currentGeo?.first, currentGeo?.second)
            if (!isActive || !destinationLookupGate.accepts(request, _mapsPulse.value.destinationQuery)) return@launch
            when (outcome) {
                is DestinationSearchOutcome.Unavailable -> {
                    _mapsPulse.update { it.withLookupUnavailable(outcome.serviceState, outcome.reason) }
                    _voiceState.update {
                        it.copy(
                            visualState = VoiceVisualState.ERROR,
                            errorServiceState = outcome.serviceState,
                            errorTitle = "${outcome.serviceState.label}: Destination Lookup Failed",
                            errorDetail = outcome.reason,
                            rmsNormalized = 0.15f
                        )
                    }
                    if (_voiceState.value.ttsConfirmationsEnabled) {
                        voiceEngine.speakConfirmation("Destination lookup unavailable for $query")
                    }
                }

                is DestinationSearchOutcome.Matches -> {
                    val candidates = outcome.candidates
                    if (candidates.isEmpty()) {
                        val msg = "No geocoded places found for \"$query\"."
                        _mapsPulse.update {
                            it.copy(
                                destinationQuery = query,
                                destinationSearchState = ServiceAvailabilityState.LIVE,
                                destinationLookupMessage = msg,
                                destinationCandidates = emptyList()
                            )
                        }
                        _voiceState.update {
                            it.copy(
                                visualState = VoiceVisualState.ERROR,
                                errorServiceState = ServiceAvailabilityState.LIVE,
                                errorTitle = "No Matching Destinations",
                                errorDetail = msg
                            )
                        }
                    } else if (candidates.size == 1) {
                        confirmDestinationCandidate(candidates.first())
                    } else {
                        val pending = PendingDestinationConfirmation(
                            spokenQuery = query,
                            candidates = candidates,
                            serviceState = outcome.serviceState
                        )
                        _mapsPulse.update {
                            it.copy(
                                destinationQuery = query,
                                destinationSearchState = outcome.serviceState,
                                destinationLookupMessage = "${candidates.size} places matched \"$query\".",
                                destinationCandidates = candidates
                            )
                        }
                        _voiceState.update {
                            it.copy(
                                visualState = VoiceVisualState.CONFIRMATION_REQUIRED,
                                pendingConfirmation = pending,
                                errorTitle = null,
                                errorDetail = null,
                                errorServiceState = null,
                                lastOutcome = VoiceCommandOutcome(
                                    category = VoiceCommandCategory.NAVIGATION,
                                    action = action,
                                    recognizedPhrase = recognizedPhrase,
                                    confirmationTitle = "Multiple matches for $query",
                                    confirmationDetail = "Tap a destination or say 'Confirm first' / 'Second'.",
                                    serviceState = outcome.serviceState,
                                    usedGeminiInterpreter = usedGemini
                                )
                            )
                        }
                        if (_voiceState.value.ttsConfirmationsEnabled) {
                            voiceEngine.speakConfirmation(
                                "Found ${candidates.size} matches for $query. Say confirm first, second, or tap to navigate."
                            )
                        }
                        navigateTo(AuvionyxModule.MAPS)
                    }
                }
            }
        }
    }

    private fun publishVoiceCommandRecognised(outcome: VoiceCommandOutcome) {
        _voiceState.update {
            it.copy(
                visualState = VoiceVisualState.COMMAND_RECOGNISED,
                pendingConfirmation = null,
                lastOutcome = outcome,
                errorTitle = null,
                errorDetail = null,
                errorServiceState = null,
                rmsNormalized = 0.25f
            )
        }
        if (_voiceState.value.ttsConfirmationsEnabled) {
            voiceEngine.speakConfirmation(outcome.confirmationTitle)
        }
    }

    private fun mapNaturalIntentToParsedCommand(intent: ParsedNaturalVoiceIntent): ParsedVoiceCommand? {
        val category = runCatching { VoiceCommandCategory.valueOf(intent.category) }.getOrNull() ?: return null
        val param = intent.parameter
        return when (intent.action) {
            "NAVIGATE_TO" -> ParsedVoiceCommand(category, VoiceCommandAction.NAVIGATE_TO, queryOrTarget = param)
            "SEARCH_PLACES" -> ParsedVoiceCommand(category, VoiceCommandAction.SEARCH_RESTAURANTS_OR_FUEL, queryOrTarget = param)
            "CHECK_TRAFFIC" -> ParsedVoiceCommand(category, VoiceCommandAction.TRAFFIC_CONDITIONS)
            "PLAY_MEDIA" -> ParsedVoiceCommand(category, VoiceCommandAction.PLAY_MUSIC)
            "PAUSE_MEDIA" -> ParsedVoiceCommand(category, VoiceCommandAction.PAUSE_MUSIC)
            "RESUME_MEDIA" -> ParsedVoiceCommand(category, VoiceCommandAction.RESUME_MUSIC)
            "NEXT_TRACK" -> ParsedVoiceCommand(category, VoiceCommandAction.NEXT_TRACK)
            "PREV_TRACK" -> ParsedVoiceCommand(category, VoiceCommandAction.PREVIOUS_TRACK)
            "SET_VOLUME" -> ParsedVoiceCommand(
                category,
                VoiceCommandAction.CHANGE_VOLUME,
                targetVolumePercent = param.toIntOrNull()?.coerceIn(0, 100) ?: 65
            )
            "OPEN_MEDIA_APP" -> ParsedVoiceCommand(
                category,
                VoiceCommandAction.OPEN_MEDIA_APP,
                mediaSource = VoiceCommandParser.parseMediaApp(param) ?: MediaAppSource.SPOTIFY
            )
            "PLAY_PLAYLIST" -> ParsedVoiceCommand(category, VoiceCommandAction.PLAY_PLAYLIST, playlistHint = param.ifBlank { "Lamentis 2077" })
            "OPEN_HUD" -> ParsedVoiceCommand(category, VoiceCommandAction.OPEN_HUD)
            "SHOW_JOURNEY" -> ParsedVoiceCommand(category, VoiceCommandAction.SHOW_JOURNEY_INFO)
            "OPEN_VEHICLE" -> ParsedVoiceCommand(category, VoiceCommandAction.DISPLAY_VEHICLE_DASHBOARD)
            "OPEN_MAPS" -> ParsedVoiceCommand(category, VoiceCommandAction.OPEN_MAPS)
            "OPEN_MUSIC" -> ParsedVoiceCommand(category, VoiceCommandAction.OPEN_MUSIC)
            "SET_LAYOUT_RATIO" -> ParsedVoiceCommand(
                category,
                VoiceCommandAction.CHANGE_DASHBOARD_LAYOUT,
                targetRatio = VoiceCommandParser.parseRatio(param) ?: DashboardSplitRatio.RATIO_60_40
            )
            "ACTIVATE_FULLSCREEN" -> ParsedVoiceCommand(
                category,
                VoiceCommandAction.ACTIVATE_FULLSCREEN,
                targetRatio = VoiceCommandParser.parseRatio(param) ?: DashboardSplitRatio.FULL_MAPS
            )
            else -> null
        }
    }

    private fun applyImmediateVoiceCommand(
        command: ParsedVoiceCommand,
        recognizedPhrase: String,
        usedGemini: Boolean,
        customConfirmation: String? = null
    ): VoiceCommandOutcome {
        return when (command.action) {
            VoiceCommandAction.TRAFFIC_CONDITIONS -> {
                navigateTo(AuvionyxModule.MAPS)
                val count = _mapsPulse.value.incidents.count { it.severity == TrafficSeverity.HIGH }
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.NAVIGATION,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Opening Maps traffic view ($count alerts)",
                    confirmationDetail = if (_mapsPulse.value.incidents.isEmpty()) "No active corridor reports." else "Traffic and route information is available in Maps.",
                    serviceState = _mapsPulse.value.mapsServiceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.PLAY_MUSIC,
            VoiceCommandAction.RESUME_MUSIC -> {
                if (!_mediaState.value.isPlaying) togglePlayPause()
                val track = _mediaState.value.currentTrack
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Playing ${track.title}",
                    confirmationDetail = "${track.artist} · Session: ${_mediaState.value.activeSessionSource.label}",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.PAUSE_MUSIC -> {
                if (_mediaState.value.isPlaying) togglePlayPause()
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Music paused",
                    confirmationDetail = "Active MediaSession paused.",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.NEXT_TRACK -> {
                nextTrack()
                val track = _mediaState.value.currentTrack
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Next track: ${track.title}",
                    confirmationDetail = "${track.artist} (source selection unchanged)",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.PREVIOUS_TRACK -> {
                previousTrack()
                val track = _mediaState.value.currentTrack
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Previous track: ${track.title}",
                    confirmationDetail = "${track.artist} (source selection unchanged)",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.CHANGE_VOLUME -> {
                val current = _mediaState.value.volumePercent
                val next = command.targetVolumePercent ?: (current + (command.volumeDeltaPercent ?: 0))
                setVolume(next)
                val applied = _mediaState.value.volumePercent
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Volume set to $applied%",
                    confirmationDetail = "Synced with Android AudioManager MUSIC stream.",
                    serviceState = ServiceAvailabilityState.LIVE,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.OPEN_MEDIA_APP -> {
                val source = command.mediaSource ?: MediaAppSource.SPOTIFY
                selectMediaSource(source)
                navigateTo(AuvionyxModule.MUSIC)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Selected source ${source.label}",
                    confirmationDetail = "Source selection updated independently of playback transport.",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.PLAY_PLAYLIST -> {
                val hint = command.playlistHint ?: "Lamentis 2077"
                val trackIdx = _mediaState.value.tracks.indexOfFirst {
                    it.title.contains(hint, ignoreCase = true) ||
                        it.album.contains(hint, ignoreCase = true) ||
                        it.artist.contains(hint, ignoreCase = true)
                }.let { if (it >= 0) it else 0 }
                selectTrack(trackIdx)
                val active = _mediaState.value.currentTrack
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.MEDIA,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Playing ${active.title}",
                    confirmationDetail = "${active.artist}",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.OPEN_HUD -> {
                navigateTo(AuvionyxModule.HUD)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.VEHICLE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Opening LumaNAV HUD",
                    confirmationDetail = "Minimalist HUD active.",
                    serviceState = _mapsPulse.value.gpsServiceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.SHOW_JOURNEY_INFO -> {
                val tel = _telemetry.value
                setHudLayoutMode(HudLayoutMode.ADVANCED)
                navigateTo(AuvionyxModule.HUD)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.VEHICLE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Journey: ${tel.remainingMinutes} min (${tel.etaTimeLabel})",
                    confirmationDetail = "${tel.remainingDistanceKm} km · ${tel.nextTurnRoad}",
                    serviceState = _mapsPulse.value.mapsServiceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.DISPLAY_VEHICLE_DASHBOARD -> {
                val tel = _telemetry.value
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.INTERFACE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Vehicle screen retired",
                    confirmationDetail = "Live speed, GPS and route telemetry remain available in Drive and HUD.",
                    serviceState = if (tel.isLiveGpsActive) ServiceAvailabilityState.LIVE else ServiceAvailabilityState.API_UNAVAILABLE,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.OPEN_MAPS -> {
                navigateTo(AuvionyxModule.MAPS)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.INTERFACE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Opening LumaNAV Maps",
                    confirmationDetail = "Navigation ready.",
                    serviceState = _mapsPulse.value.mapsServiceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.OPEN_MUSIC -> {
                navigateTo(AuvionyxModule.MUSIC)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.INTERFACE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Opening LumaNAV Music",
                    confirmationDetail = "Unified Media Hub displayed.",
                    serviceState = _mediaState.value.bridgeStatus.serviceState,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.CHANGE_DASHBOARD_LAYOUT -> {
                val ratio = command.targetRatio ?: DashboardSplitRatio.RATIO_60_40
                setDashboardRatio(ratio)
                navigateTo(AuvionyxModule.DRIVE)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.INTERFACE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Layout set to ${ratio.label}",
                    confirmationDetail = "Updated cockpit split ratio.",
                    serviceState = ServiceAvailabilityState.LIVE,
                    usedGeminiInterpreter = usedGemini
                )
            }

            VoiceCommandAction.ACTIVATE_FULLSCREEN -> {
                val ratio = command.targetRatio ?: DashboardSplitRatio.FULL_MAPS
                setDashboardRatio(ratio)
                navigateTo(AuvionyxModule.DRIVE)
                VoiceCommandOutcome(
                    category = VoiceCommandCategory.INTERFACE,
                    action = command.action,
                    recognizedPhrase = recognizedPhrase,
                    confirmationTitle = customConfirmation ?: "Fullscreen ${ratio.label} active",
                    confirmationDetail = "Expanded primary panel.",
                    serviceState = ServiceAvailabilityState.LIVE,
                    usedGeminiInterpreter = usedGemini
                )
            }

            else -> VoiceCommandOutcome(
                category = command.category,
                action = command.action,
                recognizedPhrase = recognizedPhrase,
                confirmationTitle = "Handled",
                confirmationDetail = recognizedPhrase
            )
        }
    }

    private fun setHudLayoutMode(mode: HudLayoutMode) {
        updateHudConfig(settings.value.hudConfig.copy(layoutMode = mode))
    }

    private fun bearingToCardinal(deg: Int): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = ((deg % 360) + 360) % 360
        return dirs[((normalized + 22) / 45) % 8]
    }

    override fun onCleared() {
        tripLogger.finalizeActiveTrip()
        _tripHistory.value = tripLogger.snapshot().history
        super.onCleared()
        voiceEngine.release()
        mediaSessionBridge.release()
    }
}
