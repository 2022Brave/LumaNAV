package com.example.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.model.AuvionyxModule
import com.example.data.model.VehicleTelemetry
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.NativeMapLibreView
import com.example.ui.components.rememberLumaContinuityMotion
import com.example.ui.components.rememberMovableSlot
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.viewmodel.MapsAndPulseState
import com.example.viewmodel.MediaPlayerState

internal data class ResolvedCockpitDisplay(
    val speedDisplay: Int,
    val unitLabel: String,
    val maxSpeed: Int,
    val speedLimitDisplay: Int?,
    val headingCardinal: String,
    val nextTurnDistance: String,
    val nextTurnRoad: String,
    val remainingMinutes: Int,
    val remainingKm: Float,
    val etaLabel: String,
)

@Composable
internal fun resolveCockpitDisplay(
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mapsPulse: MapsAndPulseState
): ResolvedCockpitDisplay {
    val rawSpeedKmh = (telemetry.speedKmh *
        (1f + settings.hudConfig.speedometerMatchPercent.coerceIn(0f, 10f) / 100f)).toInt()
    val speedDisplay = if (settings.useMetricUnits) {
        rawSpeedKmh
    } else {
        (rawSpeedKmh * 0.621371f).toInt()
    }
    val maxSpeed = if (settings.useMetricUnits) 160 else 100
    val unitLabel = if (settings.useMetricUnits) "km/h" else "mph"

    val nextTurnDist = if (mapsPulse.isNavigating && telemetry.nextTurnDistanceLabel != "--") {
        telemetry.nextTurnDistanceLabel
    } else {
        "--"
    }
    val nextTurnRoad = if (mapsPulse.isNavigating && telemetry.nextTurnRoad != "No Active Route") {
        telemetry.nextTurnRoad
    } else {
        "No active route"
    }
    val remMinutes = if (mapsPulse.isNavigating && telemetry.remainingMinutes > 0) telemetry.remainingMinutes else 0
    val remKm = if (mapsPulse.isNavigating && telemetry.remainingDistanceKm > 0f) telemetry.remainingDistanceKm else 0f
    val eta = if (mapsPulse.isNavigating && telemetry.etaTimeLabel != "--:--") telemetry.etaTimeLabel else "--:--"
    val limit = telemetry.speedLimitKmh?.let { if (settings.useMetricUnits) it else (it * 0.621371f).toInt() }

    return ResolvedCockpitDisplay(
        speedDisplay = speedDisplay,
        unitLabel = unitLabel,
        maxSpeed = maxSpeed,
        speedLimitDisplay = limit,
        headingCardinal = com.example.core.cockpit.MapFacingPolicy.display(com.example.ui.components.currentMapFacing()),
        nextTurnDistance = nextTurnDist,
        nextTurnRoad = nextTurnRoad,
        remainingMinutes = remMinutes,
        remainingKm = remKm,
        etaLabel = eta,
    )
}

@Composable
fun DriveDashboardScreen(
    isLandscapeWide: Boolean,
    isIdleCockpit: Boolean,
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mediaState: MediaPlayerState,
    mapsPulse: MapsAndPulseState,
    onSelectModule: (AuvionyxModule) -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val performance = com.example.core.performance.LocalDisplayPerformance.current
    val continuity = rememberLumaContinuityMotion(isLandscapeWide,
        !LocalAuvionyxMotion.current.reducedMotion && !performance.batterySaver &&
            performance.thermalStatus < 2 && performance.decision.mapFps > 30 &&
            !com.example.core.cockpit.LocalCockpitAdaptation.current.drivingRestricted)
    val mapSlot = rememberMovableSlot<Pair<Boolean, Int>> { (wide, attribution) ->
        val live = telemetry.hasTrustedMapPosition
        NativeMapLibreView(
            currentLocation = mapsPulse.currentLatLon,
            routePoints = mapsPulse.routePolylineGeo.takeUnless { mapsPulse.isExternalGoogleMapsSyncActive }.orEmpty(),
            routeProgressFraction = mapsPulse.routeProgressFraction,
            allowRouteSnap = com.example.data.maps.RoutePositionStatus.allowsMarkerSnap(telemetry.nextTurnInstruction),
            headingDegrees = telemetry.headingDegrees, accent = ElectricCyan,
            travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing && live },
                        retainedTravelBearing = telemetry.lastTravelBearingDegrees,
            livePosition = live, navigating = mapsPulse.isNavigating,
            trustedSpeedKmh = telemetry.speedKmh.takeIf { telemetry.reliableSpeed && live },
            nextTurnDistance = telemetry.nextTurnDistanceLabel, forwardLook = wide,
            attributionBottomMarginDp = attribution, modifier = Modifier.fillMaxSize()
        )
    }
    DriveLayoutGallery(
        mapSlot = mapSlot, wide = isLandscapeWide, idle = isIdleCockpit,
        settings = settings, telemetry = telemetry, mediaState = mediaState,
        mapsPulse = mapsPulse, resolved = resolveCockpitDisplay(settings, telemetry, mapsPulse),
        onSelectModule = onSelectModule, onPlayPause = onPlayPause, onNext = onNextTrack,
        onPrevious = onPrevTrack, modifier = modifier.fillMaxSize(),
        continuity = continuity
    )
}
