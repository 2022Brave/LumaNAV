package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import com.example.ui.components.maneuverIcon
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import com.example.ui.components.NativeMapLibreView
import com.example.ui.components.formatNavigationDistance
import com.example.data.model.AuvionyxModule
import com.example.data.model.HudConfig
import com.example.data.model.HudLayoutMode
import com.example.data.model.MediaTrack
import com.example.data.model.VehicleTelemetry
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.AlbumArtworkArt
import com.example.ui.components.photonLuminousTouch
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.IceBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MediaPlayerState

/**
 * Minimal driving HUD: speedometer, live navigation map, and media controls only.
 */
@Composable
fun HudScreen(
    isLandscapeWide: Boolean,
    hudConfig: HudConfig,
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mediaState: MediaPlayerState,
    currentLocation: Pair<Double, Double>?,
    routePoints: List<Pair<Double, Double>>,
    headingDegrees: Int,
    onSelectModule: (AuvionyxModule) -> Unit,
    onExitHud: () -> Unit,
    onUpdateHudConfig: (com.example.data.model.HudConfig) -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mirrorForWindshield by remember { mutableStateOf(hudConfig.mirrorFlipForWindshield) }
    val activity = LocalContext.current as? Activity
    val originalWindowBrightness = remember(activity) { activity?.window?.attributes?.screenBrightness ?: -1f }
    var hudBrightness by remember { mutableFloatStateOf(if (originalWindowBrightness in 0f..1f) originalWindowBrightness else 0.75f) }
    var glowIntensity by remember { mutableFloatStateOf(0.85f) }
    SideEffect {
        activity?.window?.let { window ->
            val attributes = window.attributes
            attributes.screenBrightness = hudBrightness.coerceIn(0.05f, 1f)
            window.attributes = attributes
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                val attributes = window.attributes
                attributes.screenBrightness = originalWindowBrightness
                window.attributes = attributes
            }
        }
    }
    var toolbarVisible by remember { mutableStateOf(true) }
    var toolbarInteraction by remember { mutableStateOf(0) }
    LaunchedEffect(toolbarInteraction) {
        delay(4_000L)
        toolbarVisible = false
    }
    val calibratedSpeedKmh = (telemetry.speedKmh *
        (1f + hudConfig.speedometerMatchPercent.coerceIn(0f, 10f) / 100f)).toInt()
    val overspeedActive = settings.overspeedThresholdKmh > 0 &&
        calibratedSpeedKmh > settings.overspeedThresholdKmh
    val overspeedTransition = rememberInfiniteTransition(label = "hudOverspeedPulse")
    val overspeedPulse by overspeedTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "hudOverspeedPulseAlpha"
    )
    val hudAccent = if (overspeedActive) Color(0xFFFF2A4B).copy(alpha = overspeedPulse)
        else ElectricCyan.copy(alpha = glowIntensity.coerceIn(0.25f, 1f))
    val speedDisplay = if (settings.useMetricUnits) calibratedSpeedKmh
        else (calibratedSpeedKmh * 0.621371f).toInt()
    val unitLabel = if (settings.useMetricUnits) "KM/H" else "MPH"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .graphicsLayer { if (mirrorForWindshield) scaleX = -1f }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            toolbarVisible = true
                            toolbarInteraction += 1
                        }
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(if (isLandscapeWide) 8.dp else 10.dp)
    ) {
        if (hudConfig.cockpitStyle == com.example.data.model.HudCockpitStyle.ARC_GAUGE) {
            ArcGaugeHudLayout(
                speed = speedDisplay,
                maxSpeed = if (settings.useMetricUnits) 160 else 100,
                unitLabel = unitLabel,
                telemetry = telemetry,
                currentLocation = currentLocation,
                routePoints = routePoints,
                headingDegrees = headingDegrees,
                accent = hudAccent,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        } else if (isLandscapeWide) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (hudConfig.layoutMode == HudLayoutMode.MINIMAL) {
                    HudMinimalTurnCard(
                        speed = speedDisplay,
                        unitLabel = unitLabel,
                        distance = telemetry.nextTurnDistanceLabel,
                        instruction = telemetry.nextTurnInstruction,
                        accent = hudAccent,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AuvionyxNativeMapPanel(
                        currentLocation = currentLocation,
                        routePoints = routePoints,
                        headingDegrees = headingDegrees,
                        accent = hudAccent,
                        isNavigating = routePoints.size >= 2,
                        nextTurnDistance = telemetry.nextTurnDistanceLabel,
                        nextTurnRoad = telemetry.nextTurnRoad,
                        nextTurnInstruction = telemetry.nextTurnInstruction,
                        telemetryDestinationLabel = telemetry.destinationLabel,
                        modifier = Modifier.fillMaxSize(),
                        show3DBuildings = hudConfig.cockpitStyle != com.example.data.model.HudCockpitStyle.WIREFRAME_MAP,
                        wireframeMode = hudConfig.cockpitStyle == com.example.data.model.HudCockpitStyle.WIREFRAME_MAP
                    )
                    HudFloatingSpeedOverlay(
                        speed = speedDisplay,
                        maxSpeed = if (settings.useMetricUnits) 160 else 100,
                        unitLabel = unitLabel,
                        accent = hudAccent,
                        landscape = true,
                        modifier = Modifier.align(Alignment.BottomStart).padding(18.dp)
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp),
                        color = Color(0xCC03070C),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("ETA ${telemetry.etaTimeLabel} · ${formatNavigationDistance(telemetry.remainingDistanceKm)}",
                            color = hudAccent, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                    HudBottomMusicBar(
                        track = mediaState.currentTrack,
                        isPlaying = mediaState.isPlaying,
                        externalArtwork = mediaState.externalArtwork,
                        isExternalSessionActive = mediaState.isExternalSessionActive,
                        accent = hudAccent,
                        onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
                        onPrevious = onPrevTrack,
                        onPlayPause = onPlayPause,
                        onNext = onNextTrack,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).width(280.dp)
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (hudConfig.layoutMode == HudLayoutMode.MINIMAL) {
                    HudMinimalTurnCard(
                        speed = speedDisplay,
                        unitLabel = unitLabel,
                        distance = telemetry.nextTurnDistanceLabel,
                        instruction = telemetry.nextTurnInstruction,
                        accent = hudAccent,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AuvionyxNativeMapPanel(
                        currentLocation = currentLocation,
                        routePoints = routePoints,
                        headingDegrees = headingDegrees,
                        accent = ElectricCyan,
                        isNavigating = routePoints.size >= 2,
                        nextTurnDistance = telemetry.nextTurnDistanceLabel,
                        nextTurnRoad = telemetry.nextTurnRoad,
                        nextTurnInstruction = telemetry.nextTurnInstruction,
                        telemetryDestinationLabel = telemetry.destinationLabel,
                        modifier = Modifier.fillMaxSize(),
                        show3DBuildings = hudConfig.cockpitStyle != com.example.data.model.HudCockpitStyle.WIREFRAME_MAP,
                        wireframeMode = hudConfig.cockpitStyle == com.example.data.model.HudCockpitStyle.WIREFRAME_MAP
                    )
                    HudFloatingSpeedOverlay(
                        speed = speedDisplay,
                        maxSpeed = if (settings.useMetricUnits) 160 else 100,
                        unitLabel = unitLabel,
                        accent = hudAccent,
                        landscape = false,
                        modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 120.dp)
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp),
                        color = Color(0xCC03070C),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("ETA ${telemetry.etaTimeLabel} · ${formatNavigationDistance(telemetry.remainingDistanceKm)}",
                            color = hudAccent, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                    HudBottomMusicBar(
                        track = mediaState.currentTrack,
                        isPlaying = mediaState.isPlaying,
                        externalArtwork = mediaState.externalArtwork,
                        isExternalSessionActive = mediaState.isExternalSessionActive,
                        accent = hudAccent,
                        onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
                        onPrevious = onPrevTrack,
                        onPlayPause = onPlayPause,
                        onNext = onNextTrack,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).width(220.dp)
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = toolbarVisible,
            enter = fadeIn(tween(220, easing = com.example.ui.components.LivingFlow.LaminarEasing)) +
                slideInVertically(tween(260, easing = com.example.ui.components.LivingFlow.LaminarEasing)) { it / 2 },
            exit = fadeOut(tween(180, easing = com.example.ui.components.LivingFlow.LaminarEasing)) +
                slideOutVertically(tween(220, easing = com.example.ui.components.LivingFlow.LaminarEasing)) { it / 2 }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp).padding(bottom = 12.dp),
                color = Color(0xD9101722),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.34f))
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                val nextStyle = when (hudConfig.cockpitStyle) {
                                    com.example.data.model.HudCockpitStyle.DIGITAL_MINIMAL -> com.example.data.model.HudCockpitStyle.ARC_GAUGE
                                    com.example.data.model.HudCockpitStyle.ARC_GAUGE -> com.example.data.model.HudCockpitStyle.WIREFRAME_MAP
                                    com.example.data.model.HudCockpitStyle.WIREFRAME_MAP -> com.example.data.model.HudCockpitStyle.DIGITAL_MINIMAL
                                }
                                val nextLayout = when (nextStyle) {
                                    com.example.data.model.HudCockpitStyle.DIGITAL_MINIMAL -> HudLayoutMode.MINIMAL
                                    com.example.data.model.HudCockpitStyle.ARC_GAUGE -> HudLayoutMode.ADVANCED
                                    com.example.data.model.HudCockpitStyle.WIREFRAME_MAP -> HudLayoutMode.NAVIGATION
                                }
                                onUpdateHudConfig(hudConfig.copy(cockpitStyle = nextStyle, layoutMode = nextLayout))
                                toolbarInteraction += 1
                            },
                            color = Color(0x66101722), shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.42f))
                        ) {
                            Text(hudConfig.cockpitStyle.label.uppercase(), color = hudAccent,
                                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                        Surface(
                            onClick = { mirrorForWindshield = !mirrorForWindshield; toolbarInteraction += 1 },
                            color = if (mirrorForWindshield) hudAccent.copy(alpha = 0.22f) else Color(0x66101722),
                            shape = RoundedCornerShape(50), border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.42f))
                        ) {
                            Text(if (mirrorForWindshield) "MIRROR · ON" else "MIRROR · OFF", color = GlassWhite,
                                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = onExitHud,
                            color = Color(0x66101722), shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, hudAccent.copy(alpha = 0.42f))
                        ) {
                            Text("✕ EXIT", color = GlassWhite, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DISPLAY", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                            Slider(value = hudBrightness, onValueChange = { hudBrightness = it; toolbarInteraction += 1 }, valueRange = 0.05f..1f)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("ACCENT GLOW", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                            Slider(value = glowIntensity, onValueChange = { glowIntensity = it; toolbarInteraction += 1 }, valueRange = 0.25f..1f)
                        }
                    }
                }
            }
        }


    }
}

@Composable
private fun ArcGaugeHudLayout(
    speed: Int,
    maxSpeed: Int,
    unitLabel: String,
    telemetry: VehicleTelemetry,
    currentLocation: Pair<Double, Double>?,
    routePoints: List<Pair<Double, Double>>,
    headingDegrees: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black)) {
        NativeMapLibreView(
            currentLocation = currentLocation,
            routePoints = routePoints,
            headingDegrees = headingDegrees,
            accent = accent,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.28f }
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.radialGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.94f)))
            )
        )
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            val availableWidth = maxWidth
            val availableHeight = maxHeight
            if (availableHeight > availableWidth) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val gaugeSize = minOf(availableWidth * 0.58f, availableHeight * 0.34f)
                    Box(
                        modifier = Modifier.size(gaugeSize).aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        HudSpeedometerGauge(speed, maxSpeed, unitLabel, accent)
                    }
                    ArcGaugeTelemetryPanel(
                        telemetry = telemetry,
                        headingDegrees = headingDegrees,
                        routePoints = routePoints,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Box(Modifier.weight(0.38f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        HudSpeedometerGauge(speed, maxSpeed, unitLabel, accent)
                    }
                    ArcGaugeTelemetryPanel(
                        telemetry = telemetry,
                        headingDegrees = headingDegrees,
                        routePoints = routePoints,
                        accent = accent,
                        modifier = Modifier.weight(0.62f).fillMaxHeight()
                    )
                }
            }
        }
    }
}
@Composable
private fun ArcGaugeTelemetryPanel(
    telemetry: VehicleTelemetry,
    headingDegrees: Int,
    routePoints: List<Pair<Double, Double>>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val distanceValue = telemetry.remainingDistanceKm.takeIf { it > 0f }?.let {
        String.format(java.util.Locale.getDefault(), "%.1f", it)
    } ?: "--"
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ArcGaugeMetric("TOP SPEED", "--", "km/h", accent, Modifier.weight(1f).fillMaxHeight())
                ArcGaugeMetric("AVG SPEED", "--", "km/h", accent, Modifier.weight(1f).fillMaxHeight())
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ArcGaugeMetric("TRIP DIST", distanceValue, "km", accent, Modifier.weight(1f).fillMaxHeight())
                ArcGaugeMetric("HEADING", "${telemetry.headingCardinal} ${headingDegrees}°", "", accent, Modifier.weight(1f).fillMaxHeight())
            }
        }
        val turnMeters = telemetry.nextTurnDistanceLabel
            .replace(",", "")
            .filter { it.isDigit() || it == '.' }
            .toFloatOrNull()
            ?.let { if (telemetry.nextTurnDistanceLabel.contains("km", ignoreCase = true)) it * 1000f else it }
        val pulseEnabled = routePoints.size >= 2 && turnMeters != null && turnMeters < 200f
        val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "hudTurnPulse")
            .animateFloat(
                initialValue = 1f,
                targetValue = 1.10f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(750),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "hudTurnArrowScale"
            ).value
        Surface(
            modifier = Modifier.fillMaxWidth().wrapContentHeight(),
            color = accent.copy(alpha = 0.13f),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    maneuverIcon(telemetry.nextTurnInstruction, routePoints.size >= 2),
                    contentDescription = "Next turn",
                    tint = accent,
                    modifier = Modifier.size(32.dp).graphicsLayer {
                        val scale = if (pulseEnabled) pulse else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (routePoints.size >= 2) telemetry.nextTurnDistanceLabel else "READY",
                        color = accent,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = if (routePoints.size >= 2) telemetry.nextTurnInstruction else "NO ACTIVE ROUTE",
                        color = GlassWhite,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}


@Composable
private fun HudFloatingSpeedOverlay(
    speed: Int,
    maxSpeed: Int,
    unitLabel: String,
    accent: Color,
    landscape: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(if (landscape) 252.dp else 236.dp, if (landscape) 204.dp else 188.dp)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.88f), Color.Black.copy(alpha = 0.48f), Color.Transparent)
                ),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        HudSpeedometerGauge(
            speed = speed,
            maxSpeed = maxSpeed,
            unitLabel = unitLabel,
            accent = accent,
            compact = !landscape
        )
    }
}

@Composable
private fun ArcGaugeMetric(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, color = GlassWhite, fontWeight = FontWeight.Bold, fontSize = 26.sp, maxLines = 1)
            if (unit.isNotBlank()) Text(unit, color = accent, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun AuvionyxNativeMapPanel(
    currentLocation: Pair<Double, Double>?,
    routePoints: List<Pair<Double, Double>>,
    headingDegrees: Int,
    accent: Color,
    isNavigating: Boolean,
    nextTurnDistance: String,
    nextTurnRoad: String,
    nextTurnInstruction: String,
    telemetryDestinationLabel: String,
    modifier: Modifier = Modifier,
    show3DBuildings: Boolean = true,
    wireframeMode: Boolean = false
) {
    Box(
        modifier = modifier
            .background(Color.Black)
            .testTag("hud_live_map_panel")
    ) {
        NativeMapLibreView(
            currentLocation = currentLocation,
            routePoints = routePoints,
            headingDegrees = headingDegrees,
            accent = accent,
            modifier = Modifier.fillMaxSize(),
            show3DBuildings = show3DBuildings,
            wireframeMode = wireframeMode
        )

        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            color = Color(0xCC03070C),
            shape = RoundedCornerShape(12.dp),
            
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = maneuverIcon(nextTurnInstruction, isNavigating),
                    contentDescription = "Next maneuver",
                    tint = accent,
                    modifier = Modifier.size(58.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isNavigating) nextTurnDistance else "READY",
                        color = GlassWhite,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        maxLines = 1
                    )
                    Text(
                        text = if (isNavigating) nextTurnInstruction.ifBlank { nextTurnRoad } else "NO ACTIVE ROUTE",
                        color = GlassWhite.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isNavigating && telemetryDestinationLabel.isNotBlank()) {
                        Text(
                            text = "TO · $telemetryDestinationLabel",
                            color = accent,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (currentLocation == null) {
            Text(
                text = "WAITING FOR GPS",
                color = GlassWhite.copy(alpha = 0.82f),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 112.dp)
                    .background(Color(0xCC03070C), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun HudSpeedometerGauge(
    speed: Int,
    maxSpeed: Int,
    unitLabel: String,
    accent: Color,
    compact: Boolean = false
) {
    val boxSize = if (compact) 114.dp else 188.dp
    val fontSize = if (compact) 34.sp else 56.sp
    val speedGlow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = 0.20f + (speed.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f) * 0.48f,
        animationSpec = androidx.compose.animation.core.tween(420),
        label = "speedReactiveArcGlow"
    )
    Box(
        modifier = Modifier
            .testTag("hud_speedometer")
            .size(boxSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = if (compact) 6.dp.toPx() else 9.dp.toPx()
            val inset = stroke / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val sweepTotal = 250f
            val startAngle = 145f
            val fraction = (speed.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f)
            val radius = arcSize.width / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f

            drawArc(
                color = GlassWhite.copy(alpha = 0.10f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent.copy(alpha = speedGlow),
                startAngle = startAngle,
                sweepAngle = sweepTotal * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke + 8.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(DeepBlue, accent, IceBlue)),
                startAngle = startAngle,
                sweepAngle = sweepTotal * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            val tipAngleRad = (startAngle + sweepTotal * fraction) * (PI / 180.0)
            val tipCenter = Offset(
                cx + cos(tipAngleRad).toFloat() * radius,
                cy + sin(tipAngleRad).toFloat() * radius
            )
            drawCircle(color = GlassWhite, radius = 3.dp.toPx(), center = tipCenter)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$speed",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                color = GlassWhite
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}

@Composable
private fun HudBottomMusicBar(
    track: MediaTrack,
    isPlaying: Boolean,
    externalArtwork: Bitmap?,
    isExternalSessionActive: Boolean,
    accent: Color,
    onOpenMusic: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_bottom_music_bar")
            .clip(RoundedCornerShape(20.dp))
            .photonLuminousTouch(pressScale = 0.98f, glowColor = accent, onClick = onOpenMusic),
        color = Color.Transparent,
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                externalArtwork != null -> Image(
                    bitmap = externalArtwork.asImageBitmap(),
                    contentDescription = "Current track album artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                )
                isExternalSessionActive -> Surface(
                    modifier = Modifier.size(44.dp),
                    color = accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.MusicNote, contentDescription = "Live media session", tint = accent)
                    }
                }
                else -> AlbumArtworkArt(
                    artVariant = track.artVariant,
                    accentColor = accent,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(44.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GlassWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .clip(CircleShape)
                        .photonLuminousTouch(pressScale = 0.90f, glowColor = accent)
                        .testTag("hud_media_prev")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = GlassWhite
                    )
                }
                Surface(
                    color = accent.copy(alpha = 0.20f),
                    shape = CircleShape,
                    border = BorderStroke(0.8.dp, accent),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("hud_media_play_pause")
                        .photonLuminousTouch(pressScale = 0.92f, glowColor = accent, onClick = onPlayPause)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = GlassWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .clip(CircleShape)
                        .photonLuminousTouch(pressScale = 0.90f, glowColor = accent)
                        .testTag("hud_media_next")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SkipNext,
                        contentDescription = "Next track",
                        tint = GlassWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun HudMinimalTurnCard(
    speed: Int,
    unitLabel: String,
    distance: String,
    instruction: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = speed.toString(),
                    color = accent,
                    fontSize = 76.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 80.sp
                )
                Text(
                    text = unitLabel,
                    color = GlassWhite.copy(alpha = 0.82f),
                    fontSize = 16.sp,
                    modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
                )
            }
            Icon(
                imageVector = maneuverIcon(instruction, distance.isNotBlank() && distance != "--"),
                contentDescription = "Next turn",
                tint = accent,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = distance,
                color = GlassWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = instruction.ifBlank { "No active route" },
                color = TextSecondary,
                style = MaterialTheme.typography.titleMedium,
                lineHeight = 22.sp,
                modifier = Modifier.fillMaxWidth().wrapContentHeight(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
}
