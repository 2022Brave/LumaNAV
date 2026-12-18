package com.example.ui.screens

import com.example.ui.components.rememberMovableSlot
import com.example.ui.components.rememberLumaContinuityMotion
import com.example.ui.components.lumaContinuityChrome
import com.example.data.model.DriveLayoutStyle
import androidx.compose.runtime.State
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.example.data.model.AuvionyxModule
import com.example.data.model.DashboardSplitRatio
import com.example.data.model.MapPlaceMarker
import com.example.data.model.ServiceAvailabilityState
import com.example.data.model.VehicleTelemetry
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.ActiveSpeedometerCard
import com.example.ui.components.opticalGlass
import com.example.ui.components.CockpitMediaPlayerCard
import com.example.ui.components.AlbumArtworkArt
import com.example.ui.components.GlassCard
import com.example.ui.components.IdleNextTurnPill
import com.example.ui.components.IdleProminentSpeedometer
import com.example.ui.components.NativeMapLibreView
import com.example.ui.components.maneuverIcon
import com.example.ui.components.LumaMotion
import com.example.ui.components.LivingFlow
import com.example.ui.components.photonLuminousTouch
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.theme.PulseClear
import com.example.ui.theme.PulseCongestion
import com.example.ui.theme.PulseSlow
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MapsAndPulseState
import com.example.viewmodel.MediaPlayerState


@Composable
private fun CockpitNativeMapPanel(
    currentLocation: Pair<Double, Double>?,
    routePoints: List<Pair<Double, Double>>,
    headingDegrees: Int,
    accent: Color,
    isNavigating: Boolean,
    liveGps: Boolean,
    travelBearing: Int?,
    nextTurnDistance: String,
    nextTurnRoad: String,
    modifier: Modifier = Modifier,
    externalGuidance: Boolean = false,
    sourceLabel: String? = null
) {
    Box(modifier = modifier.clip(RoundedCornerShape(24.dp))) {
        NativeMapLibreView(
            currentLocation = currentLocation,
            routePoints = routePoints,
            headingDegrees = headingDegrees,
            accent = ElectricCyan,
            travelBearing = travelBearing, livePosition = liveGps,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp, top = 8.dp, end = 62.dp),
            color = Color(0xCC07111D),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isNavigating) {
                    Icon(maneuverIcon(nextTurnRoad, true), "Next manoeuvre", tint = ElectricCyan, modifier = Modifier.size(36.dp))
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(nextTurnDistance.takeUnless { it == "--" || it.isBlank() } ?: "—",
                            color = ElectricCyan, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Text(com.example.data.maps.GuidanceText.withoutLeadingDistance(nextTurnRoad),
                            color = GlassWhite, style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (externalGuidance) Text(sourceLabel ?: "EXTERNAL GUIDANCE", color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        else if (routePoints.size < 2) Text("ROUTE SHAPE UNAVAILABLE", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                } else Text(if (liveGps) "GPS LIVE · NO ACTIVE ROUTE" else "WAITING FOR GPS",
                    color = GlassWhite, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            }
        }
    }
}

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
private fun resolveCockpitDisplay(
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
    notificationAccessGranted: Boolean,
    onSelectRatio: (DashboardSplitRatio) -> Unit,
    onSelectModule: (AuvionyxModule) -> Unit,
    onSelectMarker: (MapPlaceMarker) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleSatellite: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onSelectDriveLayout: (DriveLayoutStyle) -> Unit = {},
    onDriveMenuVisibilityChanged: (Boolean) -> Unit = {}
) {
    val performance = com.example.core.performance.LocalDisplayPerformance.current
    val continuity = rememberLumaContinuityMotion(settings.driveLayout to isLandscapeWide,
        !LocalAuvionyxMotion.current.reducedMotion && !performance.batterySaver &&
            performance.thermalStatus < 2 && performance.decision.mapFps > 30 &&
            !com.example.core.cockpit.LocalCockpitAdaptation.current.drivingRestricted)
    val mapSlot = rememberMovableSlot<Pair<Boolean, Int>> { (wide, attribution) ->
        val live = telemetry.hasTrustedMapPosition
        NativeMapLibreView(
            currentLocation = mapsPulse.currentLatLon,
            routePoints = mapsPulse.routePolylineGeo.takeUnless { mapsPulse.isExternalGoogleMapsSyncActive }.orEmpty(),
            routeProgressFraction = mapsPulse.routeProgressFraction,
            headingDegrees = telemetry.headingDegrees, accent = ElectricCyan,
            travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing && live },
            livePosition = live, navigating = mapsPulse.isNavigating,
            trustedSpeedKmh = telemetry.speedKmh.takeIf { telemetry.reliableSpeed && live },
            nextTurnDistance = telemetry.nextTurnDistanceLabel, forwardLook = wide,
            attributionBottomMarginDp = attribution, modifier = Modifier.fillMaxSize()
        )
    }
    Box(modifier.fillMaxSize()) {
        if (settings.driveLayout != DriveLayoutStyle.PRECISION) {
            DriveLayoutGallery(
                mapSlot = mapSlot, wide = isLandscapeWide, idle = isIdleCockpit,
                settings = settings, telemetry = telemetry, mediaState = mediaState,
                mapsPulse = mapsPulse, resolved = resolveCockpitDisplay(settings, telemetry, mapsPulse),
                onSelectModule = onSelectModule, onPlayPause = onPlayPause, onNext = onNextTrack,
                onPrevious = onPrevTrack, modifier = Modifier.fillMaxSize(),
                continuity = continuity, onSelectDriveLayout = onSelectDriveLayout,
                onDriveMenuVisibilityChanged = onDriveMenuVisibilityChanged
            )
        } else if (isLandscapeWide) {
            LandscapeCockpitSurface(
                mapSlot = mapSlot, continuity = continuity,
                isIdleCockpit = isIdleCockpit,
                settings = settings,
                telemetry = telemetry,
                mediaState = mediaState,
                mapsPulse = mapsPulse,
                onSelectModule = onSelectModule,
                onSelectMarker = onSelectMarker,
                onToggleTraffic = onToggleTraffic,
                onToggleSatellite = onToggleSatellite,
                onPlayPause = onPlayPause,
                onNextTrack = onNextTrack,
                onPrevTrack = onPrevTrack,
                onToggleShuffle = onToggleShuffle,
                onToggleFavorite = onToggleFavorite,
                onSeek = onSeek,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            SmartphonePortraitDriveDashboard(
                mapSlot = mapSlot, continuity = continuity, isIdleCockpit = isIdleCockpit,
                settings = settings,
                telemetry = telemetry,
                mediaState = mediaState,
                mapsPulse = mapsPulse,
                notificationAccessGranted = notificationAccessGranted,
                onSelectModule = onSelectModule,
                onSelectMarker = onSelectMarker,
                onToggleTraffic = onToggleTraffic,
                onToggleSatellite = onToggleSatellite,
                onPlayPause = onPlayPause,
                onNextTrack = onNextTrack,
                onPrevTrack = onPrevTrack,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onToggleFavorite = onToggleFavorite,
                onSeek = onSeek,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (!isIdleCockpit && settings.driveLayout == DriveLayoutStyle.PRECISION) {
            DriveLayoutQuickPicker(settings.driveLayout, onSelectDriveLayout,
                Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                onMenuVisibilityChanged = onDriveMenuVisibilityChanged)
        }
    }
}

/**
 * Authoritative 1280x800 Landscape Cockpit Surface:
 * Supports both:
 * 1) Active Cockpit (Image 3 blueprint): 64% Map Left | 36% Stacked Speedometer + Media Right
 * 2) Immersive Idle Cockpit (Image 2 blueprint, after 7s untouched):
 *    Full-bleed Expanded Map + Left Prominent Speedometer + Right Compact Media + Bottom Turn Pill
 */
@Composable
private fun LandscapeCockpitSurface(
    mapSlot: @Composable (Pair<Boolean, Int>) -> Unit,
    continuity: State<Float>,
    isIdleCockpit: Boolean,
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mediaState: MediaPlayerState,
    mapsPulse: MapsAndPulseState,
    onSelectModule: (AuvionyxModule) -> Unit,
    onSelectMarker: (MapPlaceMarker) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleSatellite: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val resolved = resolveCockpitDisplay(settings, telemetry, mapsPulse)
    val accent = ElectricCyan
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    var mediaExpanded by remember(settings.dashboardRatio) { mutableStateOf(settings.dashboardRatio == DashboardSplitRatio.FULL_MUSIC) }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().displayCutoutPadding().navigationBarsPadding()
            .background(Color.Black).padding(if (isIdleCockpit) 0.dp else 4.dp)
            .testTag(if (isIdleCockpit) "idle_cockpit_root" else "active_cockpit_root")
    ) {
        val cockpitWidth = maxWidth
        val short = maxHeight < 310.dp
        val instrumentWeight = com.example.core.cockpit.CockpitSizing.instrumentWeight(settings.dashboardRatio, cockpitWidth.value)
        val drivingRestricted = com.example.core.cockpit.LocalCockpitAdaptation.current.drivingRestricted
        val expanded = mediaExpanded && !short && cockpitWidth >= 540.dp && !drivingRestricted
        val mediaHeight by animateDpAsState(
            targetValue = if (expanded) 90.dp else 54.dp,
            animationSpec = if (reducedMotion || drivingRestricted) tween(0) else LumaMotion.IslandSpring,
            label = "precisionMediaHeight"
        )
        val mediaInset = if (mediaState.hasCockpitMedia) mediaHeight + 10.dp else 0.dp
        val highwayPolicy = remember { com.example.core.cockpit.NavigationFramingPolicy() }
        val highway = remember(telemetry.speedKmh, telemetry.reliableSpeed, telemetry.isLiveGpsActive, telemetry.isLocationFallback) {
            highwayPolicy.highwayMode(telemetry.speedKmh.takeIf { telemetry.reliableSpeed &&
                telemetry.isLiveGpsActive && !telemetry.isLocationFallback })
        }
        val instrumentWidth = (cockpitWidth * if (highway) 0.23f else instrumentWeight.coerceIn(0.25f, 0.38f))
            .coerceIn(92.dp, if (highway) 190.dp else 280.dp)
        val instrumentHeight = minOf(maxHeight - mediaInset - 62.dp, instrumentWidth * 0.86f)
            .coerceIn(48.dp, if (highway) 165.dp else 215.dp)
        val guidanceWidth = minOf(cockpitWidth * 0.46f, (cockpitWidth - instrumentWidth - 82.dp).coerceAtLeast(80.dp), 400.dp)
        val live = telemetry.hasTrustedMapPosition

        // A single MapLibre surface fills the cockpit, including the area behind the speed pod.
        // Attribution stays above the floating media bar; no map bitmap capture or live blur.
        mapSlot(true to (mediaInset.value.toInt() + 6))
        Box(Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 8.dp)
            .width(instrumentWidth).height(instrumentHeight)
            .lumaContinuityChrome(continuity, true)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xCF080C0F), Color(0xA9101519), Color(0xD1080C0F))))
            .opticalGlass(26.dp, GlassWhite, allowNativeBackdrop = true)
            .border(0.8.dp, GlassWhite.copy(alpha = 0.24f), RoundedCornerShape(26.dp))
            .padding(5.dp)) {
            LandscapeTelemetryPager(
                telemetry = telemetry,
                currentLocation = mapsPulse.currentLatLon,
                onOpenHud = { onSelectModule(AuvionyxModule.HUD) },
                overspeedThresholdKmh = settings.overspeedThresholdKmh,
                speedDisplay = resolved.speedDisplay,
                speedUnit = resolved.unitLabel,
                maxSpeed = resolved.maxSpeed,
                analog = settings.hudConfig.driveAnalogSpeedometer,
                modifier = Modifier.fillMaxSize()
            )
        }
        telemetry.speedLimitKmh?.takeIf { live && it in 1..200 && cockpitWidth >= 420.dp }?.let { limit ->
            Surface(Modifier.align(Alignment.CenterStart).padding(start = instrumentWidth + 16.dp)
                .size(46.dp), color = Color.White, shape = CircleShape,
                border = BorderStroke(3.dp, Color(0xFFE32D3D))) {
                Box(contentAlignment = Alignment.Center) {
                    Text((if (settings.useMetricUnits) limit else (limit * 0.621371f).toInt()).toString(),
                        color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
        if (mapsPulse.isNavigating) {
            Surface(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 64.dp)
                .width(guidanceWidth).lumaContinuityChrome(continuity, true), shape = RoundedCornerShape(20.dp),
                color = Color(0xE5091014), border = BorderStroke(0.7.dp, GlassWhite.copy(alpha = 0.18f))) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val instruction = telemetry.nextTurnInstruction.ifBlank { resolved.nextTurnRoad }
                    val guidance = com.example.core.cockpit.ProjectionGuidancePolicy.resolve(
                        true, mapsPulse.isExternalGoogleMapsSyncActive, mapsPulse.navigationSourceLabel,
                        instruction, resolved.nextTurnDistance)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (guidance.showManeuver) Box(Modifier.size(if (short) 32.dp else 40.dp), contentAlignment = Alignment.Center) {
                            Icon(maneuverIcon(instruction), "Next manoeuvre", tint = accent, modifier = Modifier.fillMaxSize())
                            com.example.data.maps.ManeuverDirectionPolicy.roundaboutExit(instruction)?.let { exit ->
                                Text(exit.toString(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            guidance.distance?.let { Text(it, color = accent, style = MaterialTheme.typography.titleLarge, maxLines = 1) }
                            Text(if (guidance.showManeuver) instruction else guidance.status, color = GlassWhite,
                                style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (mapsPulse.isExternalGoogleMapsSyncActive && guidance.showManeuver)
                                Text(guidance.status, color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (guidance.showManeuver && live) {
                                com.example.data.maps.RoadIdentityPolicy.shield(instruction)?.let { shield ->
                                    Surface(shape = RoundedCornerShape(5.dp), color = Color(0xFF12252B),
                                        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.6f))) {
                                        Text(shield, color = accent, fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (resolved.remainingKm > 0f || resolved.etaLabel != "--:--") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            if (resolved.remainingKm > 0f) CockpitMetric("REMAINING",
                                if (settings.useMetricUnits) com.example.ui.components.formatNavigationDistance(resolved.remainingKm)
                                else "%.1f mi".format(resolved.remainingKm * 0.621371f))
                            if (resolved.remainingMinutes > 0 && !short && guidanceWidth >= 210.dp)
                                CockpitMetric("TIME LEFT", "${resolved.remainingMinutes} min")
                            if (resolved.etaLabel != "--:--") CockpitMetric("ETA", resolved.etaLabel)
                        }
                    }
                    if (!mapsPulse.isExternalGoogleMapsSyncActive && live && mapsPulse.routePolylineGeo.size >= 2 &&
                        telemetry.journeyProgress.isFinite() && telemetry.journeyProgress in 0f..1f) {
                        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(GlassWhite.copy(alpha = 0.16f))) {
                            Box(Modifier.fillMaxWidth(telemetry.journeyProgress).fillMaxHeight().background(accent))
                        }
                    }
                }
            }
        }
        if (live && !short && !mapsPulse.isNavigating &&
            telemetry.currentLocationLabel.isNotBlank() && telemetry.currentLocationLabel != "Acquiring GPS…") {
            Text(telemetry.currentLocationLabel, color = GlassWhite,
                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = mediaInset + 16.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Color(0xD9091014))
                    .padding(horizontal = 10.dp, vertical = 5.dp))
        }
        if (mediaState.hasCockpitMedia) com.example.ui.components.DriveMediaIsland(
            state = mediaState, accent = accent, expanded = expanded,
            canExpand = !short && cockpitWidth >= 540.dp && !drivingRestricted,
            onExpand = { mediaExpanded = !mediaExpanded },
            onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
            onPrevious = onPrevTrack, onPlayPause = onPlayPause, onNext = onNextTrack,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp).height(mediaHeight).testTag("precision_media_strip")
        )
    }
}

@Composable
private fun CockpitMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = GlassWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Clean Portrait Phone Companion Layout (OPPO Find X10 / Galaxy S24+).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartphonePortraitDriveDashboard(
    mapSlot: @Composable (Pair<Boolean, Int>) -> Unit,
    continuity: State<Float>,
    isIdleCockpit: Boolean,
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mediaState: MediaPlayerState,
    mapsPulse: MapsAndPulseState,
    notificationAccessGranted: Boolean,
    onSelectModule: (AuvionyxModule) -> Unit,
    onSelectMarker: (MapPlaceMarker) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleSatellite: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = ElectricCyan
    val track = mediaState.currentTrack
    val resolved = resolveCockpitDisplay(settings = settings, telemetry = telemetry, mapsPulse = mapsPulse)
    var mediaExpanded by remember { mutableStateOf(false) }
    val drivingRestricted = com.example.core.cockpit.LocalCockpitAdaptation.current.drivingRestricted
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val portraitWidth = maxWidth
        val canExpand = !drivingRestricted && maxHeight >= 420.dp && portraitWidth >= 320.dp
        val expanded = mediaExpanded && canExpand
        val animatedSheetHeight by animateDpAsState(
            targetValue = if (expanded) 108.dp else 64.dp,
            animationSpec = if (reducedMotion || drivingRestricted) tween(0) else LumaMotion.IslandSpring,
            label = "portraitDriveMediaIsland"
        )

        val dockInset = if (isIdleCockpit) 0 else 64
        val mediaInset = if (mediaState.hasCockpitMedia) (if (expanded) 108 else 64) else 0
        mapSlot(false to (dockInset + mediaInset + 6))

        Row(
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                .fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                .lumaContinuityChrome(continuity, false),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top
        ) {
            PrecisionSpeedInstrument(
                speed = resolved.speedDisplay, maxSpeed = resolved.maxSpeed, unit = resolved.unitLabel,
                live = telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed, heading = resolved.headingCardinal,
                status = telemetry.speedQualityLabel,
                accent = if (telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed && settings.overspeedThresholdKmh > 0 &&
                    telemetry.speedKmh > settings.overspeedThresholdKmh) Color(0xFFFF2A4B) else accent,
                onOpenHud = { onSelectModule(AuvionyxModule.HUD) },
                analog = settings.hudConfig.driveAnalogSpeedometer,
                modifier = Modifier.size((portraitWidth * 0.40f).coerceIn(96.dp, 164.dp))
                    .clip(RoundedCornerShape(22.dp)).background(Color(0xD9091014))
                    .opticalGlass(22.dp, GlassWhite, allowOptical = false).testTag("portrait_precision_speed")
            )
            Surface(onClick = { onSelectModule(AuvionyxModule.MAPS) },
                modifier = Modifier.weight(1f), color = Color(0xE611161B), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (mapsPulse.isExternalGoogleMapsSyncActive) mapsPulse.navigationSourceLabel ?: "EXTERNAL GUIDANCE" else if (mapsPulse.isNavigating) "NEXT MANOEUVRE" else "NAVIGATION",
                        color = accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    if (!mapsPulse.isNavigating || resolved.nextTurnDistance !in setOf("--", "—")) Text(
                        if (mapsPulse.isNavigating) resolved.nextTurnDistance else "Ready",
                        color = GlassWhite, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (mapsPulse.isNavigating) telemetry.nextTurnInstruction.ifBlank { resolved.nextTurnRoad } else "Tap to open Maps",
                        color = GlassWhite, style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    if (mapsPulse.isNavigating && !mapsPulse.isExternalGoogleMapsSyncActive && telemetry.isLiveGpsActive)
                        com.example.ui.components.LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
                }
            }
        }

        if (mediaState.hasCockpitMedia) com.example.ui.components.DriveMediaIsland(
            state = mediaState, accent = accent, expanded = expanded, canExpand = canExpand,
            onExpand = { mediaExpanded = !mediaExpanded },
            onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
            onPrevious = onPrevTrack, onPlayPause = onPlayPause, onNext = onNextTrack,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .navigationBarsPadding().padding(horizontal = 8.dp).padding(bottom = if (isIdleCockpit) 4.dp else 64.dp)
                .height(animatedSheetHeight)
        )
    }
}

@Composable
private fun HaloGlanceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    statusState: ServiceAvailabilityState,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val dotColor = when (statusState) {
        ServiceAvailabilityState.LIVE -> PulseClear
        ServiceAvailabilityState.DEMO -> accent
        ServiceAvailabilityState.OFFLINE -> PulseSlow
        ServiceAvailabilityState.PERMISSION_DENIED,
        ServiceAvailabilityState.API_UNAVAILABLE -> PulseCongestion
    }

    GlassCard(
        modifier = modifier
            .testTag(testTag)
            .height(94.dp)
            .clip(RoundedCornerShape(20.dp))
            .photonLuminousTouch(pressScale = 0.96f, onClick = onClick),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GlassWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
