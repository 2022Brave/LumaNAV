package com.example.ui.screens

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
    nextTurnDistance: String,
    nextTurnRoad: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.clip(RoundedCornerShape(24.dp))) {
        NativeMapLibreView(
            currentLocation = currentLocation,
            routePoints = routePoints,
            headingDegrees = headingDegrees,
            accent = accent,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp),
            color = Color(0xCC07111D),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (isNavigating) {
                    com.example.data.maps.GuidanceText.combined(nextTurnDistance, nextTurnRoad) +
                        if (routePoints.size < 2) " · SYNC" else ""
                } else if (liveGps) {
                    "GPS LIVE · NO ACTIVE ROUTE"
                } else {
                    "WAITING FOR GPS"
                },
                color = GlassWhite,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

private data class ResolvedCockpitDisplay(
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
        headingCardinal = telemetry.headingCardinal,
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var flatLaunchConsumed by remember { mutableStateOf(false) }
    DisposableEffect(settings.hudConfig.layFlatToStartHud) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val screenUpAndFlat = kotlin.math.abs(x) < 2.0f &&
                    kotlin.math.abs(y) < 2.0f && z > 8.5f
                if (screenUpAndFlat && !flatLaunchConsumed && settings.hudConfig.layFlatToStartHud) {
                    flatLaunchConsumed = true
                    onSelectModule(AuvionyxModule.HUD)
                } else if (!screenUpAndFlat) {
                    flatLaunchConsumed = false
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (settings.hudConfig.layFlatToStartHud && sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { manager.unregisterListener(listener) }
    }

    if (isLandscapeWide) {
        LandscapeCockpitSurface(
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
            modifier = modifier
        )
    } else {
        SmartphonePortraitDriveDashboard(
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
            modifier = modifier
        )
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
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    var mediaExpanded by remember { mutableStateOf(false) }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().displayCutoutPadding().navigationBarsPadding()
            .background(Color.Black).padding(if (isIdleCockpit) 10.dp else 4.dp)
            .testTag(if (isIdleCockpit) "idle_cockpit_root" else "active_cockpit_root")
    ) {
        val cockpitWidth = maxWidth
        val short = maxHeight < 310.dp
        val instrumentWeight = if (cockpitWidth < 540.dp) 0.38f else 0.34f
        val drivingRestricted = com.example.core.cockpit.LocalCockpitAdaptation.current.drivingRestricted
        val expanded = mediaExpanded && !short && !drivingRestricted
        val mediaHeight by animateDpAsState(
            targetValue = if (expanded) 78.dp else 60.dp,
            animationSpec = tween(if (reducedMotion) 0 else LumaMotion.CompactDurationMs, easing = LumaMotion.LaminarEasing),
            label = "precisionMediaHeight"
        )
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LandscapeTelemetryPager(
                    telemetry = telemetry,
                    currentLocation = mapsPulse.currentLatLon,
                    onOpenHud = { onSelectModule(AuvionyxModule.HUD) },
                    overspeedThresholdKmh = settings.overspeedThresholdKmh,
                    speedDisplay = resolved.speedDisplay,
                    speedUnit = resolved.unitLabel,
                    maxSpeed = resolved.maxSpeed,
                    analog = settings.hudConfig.driveAnalogSpeedometer,
                    modifier = Modifier.weight(instrumentWeight).fillMaxHeight()
                )
                Column(Modifier.weight(1f - instrumentWeight).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CockpitNativeMapPanel(
                        currentLocation = mapsPulse.currentLatLon,
                        routePoints = mapsPulse.routePolylineGeo,
                        headingDegrees = telemetry.headingDegrees,
                        accent = accent,
                        isNavigating = mapsPulse.isNavigating,
                        liveGps = telemetry.isLiveGpsActive,
                        nextTurnDistance = resolved.nextTurnDistance,
                        nextTurnRoad = telemetry.nextTurnInstruction.ifBlank { resolved.nextTurnRoad },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                    if (mapsPulse.isNavigating && !short && cockpitWidth >= 540.dp) {
                        Surface(color = Color(0xFF11161B), shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                CockpitMetric("REMAINING", if (resolved.remainingKm > 0f)
                                    if (settings.useMetricUnits) "%.1f km".format(resolved.remainingKm)
                                    else "%.1f mi".format(resolved.remainingKm * 0.621371f) else "—")
                                CockpitMetric("ETA", resolved.etaLabel)
                            }
                        }
                    }
                }
            }
            Surface(color = Color(0xFF11161B), shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(mediaHeight).testTag("precision_media_strip")) {
                val track = mediaState.currentTrack
                Column(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                    .opticalGlass(18.dp, accent, artwork = mediaState.externalArtwork)
                    .padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onSelectModule(AuvionyxModule.MUSIC) }) {
                            if (mediaState.externalArtwork != null) {
                                Image(mediaState.externalArtwork.asImageBitmap(), "Album artwork",
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else if (track.id != "idle_none") {
                                AlbumArtworkArt(track.artVariant, track.adaptiveColor, 10.dp, Modifier.fillMaxSize())
                            } else {
                                Box(Modifier.fillMaxSize().background(Color(0xFF222B32)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.MusicNote, "No active media", tint = TextSecondary)
                                }
                            }
                        }
                        Column(Modifier.weight(1f).clickable { onSelectModule(AuvionyxModule.MUSIC) }) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = GlassWhite,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(mediaState.externalAppLabel, track.artist.takeIf { it.isNotBlank() }).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = TextSecondary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = onPrevTrack, modifier = Modifier.size(48.dp).testTag("precision_media_prev")) {
                            Icon(Icons.Outlined.SkipPrevious, "Previous track", tint = GlassWhite)
                        }
                        Surface(onClick = onPlayPause, color = GlassWhite, shape = CircleShape,
                            modifier = Modifier.size(48.dp).testTag("precision_media_play_pause")) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(if (mediaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    if (mediaState.isPlaying) "Pause" else "Play", tint = Color.Black)
                            }
                        }
                        IconButton(onClick = onNextTrack, modifier = Modifier.size(48.dp).testTag("precision_media_next")) {
                            Icon(Icons.Outlined.SkipNext, "Next track", tint = GlassWhite)
                        }
                        if (!short && cockpitWidth >= 420.dp && !drivingRestricted) {
                            IconButton(onClick = { mediaExpanded = !mediaExpanded }, modifier = Modifier.size(48.dp)) {
                                Text(if (expanded) "⌄" else "⌃", color = accent, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                    if (expanded && track.id != "idle_none") {
                        val fraction = (mediaState.effectivePositionSec.toFloat() / track.durationSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(com.example.ui.components.formatDuration(mediaState.effectivePositionSec),
                                color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                            Box(Modifier.weight(1f).padding(horizontal = 8.dp).height(3.dp)
                                .clip(CircleShape).background(GlassWhite.copy(alpha = 0.12f))) {
                                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(accent))
                            }
                            Text(com.example.ui.components.formatDuration(track.durationSec),
                                color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CockpitMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall, color = GlassWhite, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Clean Portrait Phone Companion Layout (OPPO Find X10 / Galaxy S24+).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartphonePortraitDriveDashboard(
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
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val track = mediaState.currentTrack
    val resolved = resolveCockpitDisplay(settings = settings, telemetry = telemetry, mapsPulse = mapsPulse)
    var mapFraction by remember { mutableStateOf(0.85f) }
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val portraitWidth = maxWidth
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val collapsed = mapFraction >= 0.75f
        val expanded = mapFraction <= 0.45f
        val sheetHeight = when {
            collapsed -> 88.dp
            expanded -> (maxHeight * 0.42f).coerceAtMost(300.dp)
            else -> (maxHeight * 0.29f).coerceIn(150.dp, 220.dp)
        }
        val animatedSheetHeight by animateDpAsState(
            targetValue = sheetHeight,
            animationSpec = tween(
                durationMillis = if (LocalAuvionyxMotion.current.reducedMotion) 0 else 360,
                easing = LivingFlow.LaminarEasing
            ),
            label = "portraitDriveMediaSheetHeight"
        )

        NativeMapLibreView(
            currentLocation = mapsPulse.currentLatLon,
            routePoints = mapsPulse.routePolylineGeo,
            headingDegrees = telemetry.headingDegrees,
            accent = accent,
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                .fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top
        ) {
            PrecisionSpeedInstrument(
                speed = resolved.speedDisplay, maxSpeed = resolved.maxSpeed, unit = resolved.unitLabel,
                live = telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed, heading = resolved.headingCardinal,
                accent = if (telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed && settings.overspeedThresholdKmh > 0 &&
                    telemetry.speedKmh > settings.overspeedThresholdKmh) Color(0xFFFF2A4B) else accent,
                onOpenHud = { onSelectModule(AuvionyxModule.HUD) },
                analog = settings.hudConfig.driveAnalogSpeedometer,
                modifier = Modifier.size((portraitWidth * 0.40f).coerceIn(96.dp, 144.dp)).testTag("portrait_precision_speed")
            )
            Surface(onClick = { onSelectModule(AuvionyxModule.MAPS) },
                modifier = Modifier.weight(1f), color = Color(0xE611161B), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (mapsPulse.isExternalGoogleMapsSyncActive) "LIVE SYNC" else if (mapsPulse.isNavigating) "NEXT MANOEUVRE" else "NAVIGATION",
                        color = accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Text(if (mapsPulse.isNavigating) resolved.nextTurnDistance else "Ready",
                        color = GlassWhite, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(if (mapsPulse.isNavigating) telemetry.nextTurnInstruction.ifBlank { resolved.nextTurnRoad } else "Tap to open Maps",
                        color = GlassWhite, style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    if (mapsPulse.isNavigating && !mapsPulse.isExternalGoogleMapsSyncActive && telemetry.isLiveGpsActive)
                        com.example.ui.components.LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
                }
            }
        }

        Box(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(horizontal = 10.dp).padding(bottom = 80.dp).height(animatedSheetHeight)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xE611161B))
                .opticalGlass(24.dp, accent, artwork = mediaState.externalArtwork)
                .border(0.7.dp, GlassWhite.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                .pointerInput(totalHeightPx) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            if (totalHeightPx > 0f) mapFraction = (mapFraction + dragAmount / totalHeightPx).coerceIn(0.25f, 0.88f)
                        },
                        onDragEnd = {
                            mapFraction = when {
                                mapFraction >= 0.73f -> 0.85f
                                mapFraction <= 0.45f -> 0.30f
                                else -> 0.60f
                            }
                        }
                    )
                }
        ) {
            Box(Modifier.align(Alignment.TopCenter).size(width = 76.dp, height = 22.dp)
                .clickable { mapFraction = if (collapsed) 0.60f else 0.85f },
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 34.dp, height = 4.dp).clip(CircleShape)
                    .background(GlassWhite.copy(alpha = 0.65f)))
            }

            if (collapsed) {
                Row(Modifier.fillMaxSize().padding(start = 12.dp, end = 8.dp, top = 18.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (portraitWidth < 340.dp) 3.dp else 7.dp)) {
                    if (mediaState.externalArtwork != null) {
                        Image(bitmap = mediaState.externalArtwork.asImageBitmap(), contentDescription = "Current track album artwork",
                            contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)))
                    } else AlbumArtworkArt(track.artVariant, track.adaptiveColor, 9.dp, Modifier.size(40.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(track.title, color = GlassWhite, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                            softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                        Text(listOfNotNull(mediaState.externalAppLabel, track.artist.takeIf { it.isNotBlank() }).joinToString(" · "), color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(onClick = onPrevTrack, modifier = Modifier.size(48.dp), color = Color.White.copy(alpha = 0.08f), shape = CircleShape) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.SkipPrevious, "Previous track", tint = GlassWhite) }
                    }
                    Surface(onClick = onPlayPause, modifier = Modifier.size(48.dp), color = Color.White, shape = CircleShape) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (mediaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (mediaState.isPlaying) "Pause" else "Play", tint = Color(0xFF071016), modifier = Modifier.size(21.dp))
                        }
                    }
                    Surface(onClick = onNextTrack, modifier = Modifier.size(48.dp), color = Color.White.copy(alpha = 0.08f), shape = CircleShape) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.SkipNext, "Next track", tint = GlassWhite) }
                    }
                }
            } else {
                CockpitMediaPlayerCard(
                    track = track, source = mediaState.activeSessionSource, isPlaying = mediaState.isPlaying,
                    isShuffle = mediaState.isShuffle, isRepeat = mediaState.isRepeat,
                    isFavorite = track.id in mediaState.favoriteIds, positionSec = mediaState.effectivePositionSec,
                    compactMode = false, externalArtwork = mediaState.externalArtwork,
                    onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) }, onPlayPause = onPlayPause,
                    onNextTrack = onNextTrack, onPrevTrack = onPrevTrack, onToggleShuffle = onToggleShuffle,
                    onToggleRepeat = onToggleRepeat, onToggleFavorite = { onToggleFavorite(track.id) }, onSeek = onSeek,
                    artworkSize = if (expanded) 104.dp else 66.dp, showRepeat = true,
                    mediaFirstMode = expanded,
                    playerLabel = mediaState.externalAppLabel,
                    modifier = Modifier.fillMaxSize().then(if (expanded) Modifier else Modifier.padding(top = 17.dp))
                )
            }
        }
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
