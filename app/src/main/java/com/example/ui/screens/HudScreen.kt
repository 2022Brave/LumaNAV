package com.example.ui.screens

import com.example.ui.components.rememberMovableSlot
import android.app.Activity
import android.graphics.Bitmap
import android.os.SystemClock
import com.example.core.cockpit.HudProjectionPolicy
import com.example.core.cockpit.CockpitSizing
import com.example.data.model.HudInstrumentProfile
import com.example.data.model.HudPosition
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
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
import com.example.ui.components.GlassRangeSlider
import com.example.ui.components.opticalGlass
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
import com.example.ui.theme.LocalAuvionyxMotion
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
import com.example.ui.components.ProjectionSpeed
import com.example.ui.components.ProjectionGuidance
import com.example.ui.components.RouteRibbon
import com.example.ui.components.ProjectionJourney
import com.example.ui.components.ProjectionClock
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
    modifier: Modifier = Modifier,
    isNavigating: Boolean = routePoints.size >= 2,
    navigationSourceLabel: String? = null,
    externalGuidance: Boolean = false
) {
    val mirrorForWindshield = hudConfig.mirrorFlipForWindshield
    val landscapeProfile = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val savedInstruments = CockpitSizing.profile(hudConfig, landscapeProfile)
    var instrumentEditor by remember(landscapeProfile) { mutableStateOf(false) }
    var instrumentDraft by remember(landscapeProfile, savedInstruments) { mutableStateOf(savedInstruments) }
    var instrumentField by remember(landscapeProfile) { mutableStateOf(0) }
    val activity = LocalContext.current as? Activity
    val originalWindowBrightness = remember(activity) { activity?.window?.attributes?.screenBrightness ?: -1f }
    var hudBrightness by remember(hudConfig.projectionBrightness) { mutableFloatStateOf(HudProjectionPolicy.brightness(hudConfig.projectionBrightness)) }
    var glowIntensity by remember(hudConfig.projectionIntensity) { mutableFloatStateOf(HudProjectionPolicy.intensity(hudConfig.projectionIntensity)) }
    fun parkedForAdjustment(): Boolean = HudProjectionPolicy.canAdjust(telemetry, SystemClock.elapsedRealtime())
    fun explainAdjustmentLock() {
        android.widget.Toast.makeText(activity ?: return,
            if (!telemetry.isLiveGpsActive || !telemetry.reliableSpeed) "Waiting for reliable GPS speed. Stop safely to adjust HUD."
            else "Stop safely to adjust HUD.", android.widget.Toast.LENGTH_SHORT).show()
    }
    var showDisplayControls by remember { mutableStateOf(false) }
    var checkTime by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(showDisplayControls) {
        while (showDisplayControls) {
            checkTime = SystemClock.elapsedRealtime()
            delay(500L)
        }
    }
    val canAdjust = HudProjectionPolicy.canAdjust(telemetry, maxOf(checkTime, SystemClock.elapsedRealtime()))
    var geometryDraft by remember(hudConfig.projectionScale, hudConfig.projectionTilt,
        hudConfig.projectionX, hudConfig.projectionY, hudConfig.projectionVerticalFlip) { mutableStateOf(hudConfig) }
    var geometryEditor by remember { mutableStateOf(false) }
    var alignmentGrid by remember { mutableStateOf(false) }
    var geometryField by remember { mutableStateOf(0) }
    val projectedConfig = if (showDisplayControls && geometryEditor && canAdjust) geometryDraft else hudConfig
    val instruments = if (showDisplayControls && instrumentEditor && canAdjust) instrumentDraft else savedInstruments
    val instrumentScale = instruments.gaugeScale
    val speedPosition = instruments.gaugePosition
    val portraitAlignment = when (speedPosition) {
        HudPosition.LEFT -> Alignment.CenterStart
        HudPosition.CENTER -> Alignment.Center
        HudPosition.RIGHT -> Alignment.CenterEnd
    }
    fun persistDisplay() {
        if (parkedForAdjustment()) onUpdateHudConfig(hudConfig.copy(projectionBrightness = hudBrightness, projectionIntensity = glowIntensity))
        else {
            hudBrightness = HudProjectionPolicy.brightness(hudConfig.projectionBrightness)
            glowIntensity = HudProjectionPolicy.intensity(hudConfig.projectionIntensity)
        }
    }
    SideEffect {
        activity?.window?.let { window ->
            val attributes = window.attributes
            val brightness = hudBrightness.coerceIn(0.05f, 1f)
            if (attributes.screenBrightness != brightness) {
                attributes.screenBrightness = brightness
                window.attributes = attributes
            }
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
    LaunchedEffect(canAdjust) {
        if (!canAdjust) {
            showDisplayControls = false
            geometryEditor = false
            instrumentEditor = false
            instrumentDraft = savedInstruments
            alignmentGrid = false
            geometryDraft = hudConfig
            hudBrightness = HudProjectionPolicy.brightness(hudConfig.projectionBrightness)
            glowIntensity = HudProjectionPolicy.intensity(hudConfig.projectionIntensity)
        }
    }
    LaunchedEffect(toolbarInteraction, showDisplayControls) {
        if (!showDisplayControls) {
            delay(4_000L)
            toolbarVisible = false
        }
    }
    val calibratedSpeedKmh = (telemetry.speedKmh *
        (1f + hudConfig.speedometerMatchPercent.coerceIn(0f, 10f) / 100f)).toInt()
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val overspeedActive = HudProjectionPolicy.isOverspeed(telemetry, settings.overspeedThresholdKmh)
    val hudAccent = ElectricCyan.copy(alpha = glowIntensity)
    val speedAccent = if (overspeedActive) Color(0xFFFF2A4B) else hudAccent
    val speedDisplay = if (!telemetry.isLiveGpsActive || telemetry.isLocationFallback || !telemetry.reliableSpeed) -1 else if (settings.useMetricUnits) calibratedSpeedKmh
        else (calibratedSpeedKmh * 0.621371f).toInt()
    val warningLabel = if (overspeedActive) {
        val threshold = if (settings.useMetricUnits) settings.overspeedThresholdKmh else (settings.overspeedThresholdKmh * 0.621371f).toInt()
        "SET ALERT · $threshold ${if (settings.useMetricUnits) "KM/H" else "MPH"}"
    } else ""
    val unitLabel = if (settings.useMetricUnits) "KM/H" else "MPH"

    val isArcGauge = hudConfig.cockpitStyle == com.example.data.model.HudCockpitStyle.ARC_GAUGE
    val isMapHud = !isArcGauge
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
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
            }
    ) {
        // The toolbar has its own layout space: it can never cover live guidance.
        Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer {
            val g = HudProjectionPolicy.geometry(size.width, size.height, projectedConfig.projectionScale,
                projectedConfig.projectionTilt, projectedConfig.projectionX, projectedConfig.projectionY)
            scaleX = if (mirrorForWindshield) -g.scale else g.scale
            scaleY = if (projectedConfig.projectionVerticalFlip) -g.scale else g.scale
            rotationZ = g.tilt
            translationX = g.x
            translationY = g.y
        }) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 3.dp)) {
            val wide = maxWidth > maxHeight
            val tallPortrait = !wide && maxHeight >= 380.dp
            val compact = maxHeight < 230.dp || maxWidth < 320.dp
            val showContext = !instruments.focus && !compact && !showDisplayControls
            val showRibbon = !isArcGauge && (currentLocation != null || (isNavigating && !externalGuidance && routePoints.size >= 2))
            val showMusic = showContext && !showDisplayControls &&
                maxHeight >= 340.dp && HudProjectionPolicy.showMedia(hudConfig.showMediaInfo, mirrorForWindshield, mediaState.hasCockpitMedia)
            val speed = rememberMovableSlot<Modifier> { slot ->
                ProjectionSpeed(speedDisplay, unitLabel, speedAccent, warningLabel,
                    instruments.gaugeScale, if (isArcGauge) (if (settings.useMetricUnits) 160 else 100) else null,
                    glowIntensity, slot, status = telemetry.speedQualityLabel)
            }
            val guidance = rememberMovableSlot<Modifier> { slot ->
                ProjectionGuidance(telemetry, isNavigating, hudAccent, instruments.largeGuidance,
                    showContext, slot, externalGuidance, navigationSourceLabel)
            }
            val ribbon = rememberMovableSlot<Modifier> { slot ->
                // Genuine street graph instead of an isolated route line. Texture-backed native
                // map remains inside the same mirror/scale/tilt transform as the other instruments.
                val live = telemetry.hasTrustedMapPosition
                Box(slot, contentAlignment = Alignment.Center) {
                    if (showRibbon) NativeMapLibreView(
                        currentLocation = currentLocation,
                        routePoints = routePoints.takeIf { isNavigating && !externalGuidance }.orEmpty(),
                        headingDegrees = headingDegrees,
                        accent = hudAccent,
                        travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing && live },
                        livePosition = live,
                        navigating = isNavigating,
                        trustedSpeedKmh = telemetry.speedKmh.takeIf { telemetry.reliableSpeed && live },
                        nextTurnDistance = telemetry.nextTurnDistanceLabel,
                        modifier = Modifier.fillMaxSize(),
                        attributionBottomMarginDp = 8,
                        wireframeMode = true,
                        show3DBuildings = false,
                        projectionMode = true,
                        forwardLook = true
                    ) else Text("Waiting for GPS", color = hudAccent, fontSize = 12.sp)
                    if (externalGuidance && live) Text("POSITION MAP · ROUTE NOT SHARED",
                        color = hudAccent, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        modifier = Modifier.align(Alignment.TopCenter).background(Color.Black).padding(3.dp))
                    if (!live && currentLocation != null) Text("GPS unavailable · last position",
                        color = hudAccent, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, modifier = Modifier.align(Alignment.TopCenter)
                            .background(Color.Black).padding(3.dp))
                }
            }
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (showContext) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    com.example.ui.components.ProjectionContextStrip(
                        accent = hudAccent, telemetry = telemetry, location = currentLocation,
                        source = navigationSourceLabel?.takeIf { isNavigating && it.isNotBlank() } ?: "LumaNAV",
                        showCompass = hudConfig.showCompass, metric = settings.useMetricUnits,
                        showCoordinates = wide && parkedForAdjustment() && !mirrorForWindshield
                    )
                }
                if (wide) {
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isNavigating) {
                            if (showRibbon && speedPosition == HudPosition.RIGHT) {
                                ribbon(Modifier.weight(1.45f).fillMaxHeight()); speed(Modifier.weight(1f).fillMaxHeight())
                            } else if (showRibbon) {
                                speed(Modifier.weight(1f).fillMaxHeight()); ribbon(Modifier.weight(1.45f).fillMaxHeight())
                            } else speed(Modifier.fillMaxSize())
                        } else if (showRibbon) {
                            when (speedPosition) {
                                HudPosition.LEFT -> { speed(Modifier.weight(1.1f).fillMaxHeight()); guidance(Modifier.weight(1.0f).fillMaxHeight()); ribbon(Modifier.weight(1.55f).fillMaxHeight()) }
                                HudPosition.RIGHT -> { ribbon(Modifier.weight(1.55f).fillMaxHeight()); guidance(Modifier.weight(1.0f).fillMaxHeight()); speed(Modifier.weight(1.1f).fillMaxHeight()) }
                                HudPosition.CENTER -> { guidance(Modifier.weight(1.0f).fillMaxHeight()); speed(Modifier.weight(1.1f).fillMaxHeight()); ribbon(Modifier.weight(1.55f).fillMaxHeight()) }
                            }
                        } else if (speedPosition == HudPosition.RIGHT) {
                            guidance(Modifier.weight(1f).fillMaxHeight()); speed(Modifier.weight(1.25f).fillMaxHeight())
                        } else {
                            speed(Modifier.weight(1.25f).fillMaxHeight()); guidance(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    Box(Modifier.weight(if (showRibbon) 1.05f else 1.35f).fillMaxWidth(), contentAlignment = portraitAlignment) {
                        speed(Modifier.fillMaxWidth(if (speedPosition == HudPosition.CENTER) 1f else 0.86f).fillMaxHeight())
                    }
                    if (showRibbon) ribbon(Modifier.weight(if (isNavigating) 2.15f else 2.35f).fillMaxWidth())
                    if (isNavigating) guidance(Modifier.weight(1.15f).fillMaxWidth())
                    else if (!showRibbon && showContext && tallPortrait) {
                        com.example.ui.components.ProjectionIdleTrip(telemetry, hudAccent, settings.useMetricUnits,
                            hudConfig.showCompass, Modifier.weight(.85f).fillMaxWidth())
                    }
                }
                ProjectionJourney(telemetry, isNavigating, hudConfig.showEta, hudConfig.showJourneyProgress, hudAccent,
                    useMetricUnits = settings.useMetricUnits)
                if (showMusic) HudBottomMusicBar(
                    track = mediaState.currentTrack, isPlaying = mediaState.isPlaying,
                    externalArtwork = mediaState.externalArtwork,
                    isExternalSessionActive = mediaState.isExternalSessionActive,
                    accent = hudAccent, onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
                    onPrevious = onPrevTrack, onPlayPause = onPlayPause, onNext = onNextTrack,
                    modifier = Modifier.fillMaxWidth())
            }
        }
        if (showDisplayControls && geometryEditor && canAdjust && alignmentGrid) {
            Canvas(Modifier.matchParentSize()) {
                for (i in 1..3) {
                    val x = size.width * i / 4f
                    val y = size.height * i / 4f
                    drawLine(ElectricCyan.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    drawLine(ElectricCyan.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
            }
        }
        }
        // Reclaim the entire hidden toolbar area; no permanent black footer.
        Box(Modifier.fillMaxWidth().then(if (toolbarVisible && !(showDisplayControls && canAdjust)) Modifier.heightIn(min = 60.dp) else Modifier)) {
        androidx.compose.animation.AnimatedVisibility(
            modifier = Modifier.fillMaxWidth(),
            visible = toolbarVisible,
            enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 160))
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                color = Color.Black,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = {
                                // Single-tap display mode is not a calibration editor.
                                val nextStyle = when (hudConfig.cockpitStyle) {
                                    com.example.data.model.HudCockpitStyle.ARC_GAUGE -> com.example.data.model.HudCockpitStyle.WIREFRAME_MAP
                                    com.example.data.model.HudCockpitStyle.WIREFRAME_MAP -> com.example.data.model.HudCockpitStyle.ARC_GAUGE
                                }
                                val nextLayout = when (nextStyle) {
                                    com.example.data.model.HudCockpitStyle.ARC_GAUGE -> HudLayoutMode.ADVANCED
                                    com.example.data.model.HudCockpitStyle.WIREFRAME_MAP -> HudLayoutMode.NAVIGATION
                                }
                                onUpdateHudConfig(hudConfig.copy(cockpitStyle = nextStyle, layoutMode = nextLayout))
                                toolbarInteraction += 1
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            color = Color(0x44202A30), shape = RoundedCornerShape(50)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(if (isArcGauge) "Arc" else "Map", color = hudAccent, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                        Surface(onClick = { if (mirrorForWindshield || parkedForAdjustment()) { onUpdateHudConfig(hudConfig.copy(mirrorFlipForWindshield = !mirrorForWindshield)); toolbarInteraction += 1 } else { explainAdjustmentLock(); toolbarInteraction += 1 } },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            color = if (mirrorForWindshield) hudAccent.copy(alpha = 0.22f) else Color(0x66101722),
                            shape = RoundedCornerShape(50)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(if (mirrorForWindshield) "Mirrored" else "Mirror", color = if (canAdjust || mirrorForWindshield) GlassWhite else GlassWhite.copy(alpha = 0.55f), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Surface(onClick = { if (parkedForAdjustment()) {
                            showDisplayControls = !showDisplayControls
                            geometryEditor = false
                            instrumentEditor = false
                            instrumentDraft = savedInstruments
                            geometryDraft = hudConfig
                            alignmentGrid = false
                            toolbarInteraction += 1
                        } else { explainAdjustmentLock(); toolbarInteraction += 1 } },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp), color = Color(0x44202A30), shape = RoundedCornerShape(50)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(if (!canAdjust) "Park to edit" else if (showDisplayControls) "Hide" else "Adjust", color = GlassWhite, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                        Surface(onClick = onExitHud, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            color = Color(0x44202A30), shape = RoundedCornerShape(50)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("Exit", color = GlassWhite, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                    AnimatedVisibility(visible = showDisplayControls && canAdjust,
                        enter = fadeIn(tween(if (reducedMotion) 0 else 150)),
                        exit = fadeOut(tween(if (reducedMotion) 0 else 100))) {
                    Column(Modifier.fillMaxWidth().heightIn(max = 144.dp)
                        .verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(onClick = { if (parkedForAdjustment()) {
                            geometryEditor = !geometryEditor
                            instrumentEditor = false
                            instrumentDraft = savedInstruments
                            geometryDraft = hudConfig
                            alignmentGrid = false
                        } }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(if (geometryEditor) "Display controls" else "Projection calibration", color = ElectricCyan,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Surface(onClick = { if (parkedForAdjustment()) {
                            instrumentEditor = !instrumentEditor
                            geometryEditor = false
                            alignmentGrid = false
                            instrumentDraft = savedInstruments
                        } }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(if (instrumentEditor) "Display" else "Instruments", color = ElectricCyan,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (instrumentEditor) {
                        InstrumentProfileEditor(
                            profile = instrumentDraft,
                            landscape = landscapeProfile,
                            field = instrumentField,
                            onField = { if (parkedForAdjustment()) instrumentField = (instrumentField + 1) % 3 },
                            onChange = { if (parkedForAdjustment()) instrumentDraft = it },
                            onReset = { if (parkedForAdjustment()) instrumentDraft = CockpitSizing.defaultProfile(hudConfig, landscapeProfile) },
                            onSave = { if (parkedForAdjustment()) {
                                onUpdateHudConfig(CockpitSizing.withProfile(hudConfig, landscapeProfile, instrumentDraft))
                                instrumentEditor = false
                            } }
                        )
                    } else if (geometryEditor) {
                        ProjectionGeometryEditor(
                            draft = geometryDraft, field = geometryField, grid = alignmentGrid,
                            onField = { if (parkedForAdjustment()) geometryField = (geometryField + 1) % 4 },
                            onGrid = { if (parkedForAdjustment()) alignmentGrid = !alignmentGrid },
                            onChange = { if (parkedForAdjustment()) geometryDraft = it },
                            onSave = {
                                if (parkedForAdjustment()) {
                                    onUpdateHudConfig(hudConfig.copy(
                                        projectionScale = geometryDraft.projectionScale,
                                        projectionTilt = geometryDraft.projectionTilt,
                                        projectionX = geometryDraft.projectionX,
                                        projectionY = geometryDraft.projectionY,
                                        projectionVerticalFlip = geometryDraft.projectionVerticalFlip))
                                    geometryEditor = false
                                    alignmentGrid = false
                                }
                            }
                        )
                    } else Row(Modifier.clip(RoundedCornerShape(16.dp)).opticalGlass(16.dp, GlassWhite)
                        .padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DISPLAY", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                            GlassRangeSlider(value = hudBrightness, onValueChange = { if (parkedForAdjustment()) { hudBrightness = it; toolbarInteraction += 1 } }, valueRange = 0.05f..1f, accent = hudAccent, onValueChangeFinished = { persistDisplay() })
                        }
                        Column(Modifier.weight(1f)) {
                            Text("ACCENT GLOW", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                            GlassRangeSlider(value = glowIntensity, onValueChange = { if (parkedForAdjustment()) { glowIntensity = it; toolbarInteraction += 1 } }, valueRange = 0.25f..1f, accent = hudAccent, onValueChangeFinished = { persistDisplay() })
                        }
                    }
                    }
                    }
                }
            }
        }
        }
    }
}

}

@Composable
private fun ProjectionGeometryEditor(
    draft: HudConfig,
    field: Int,
    grid: Boolean,
    onField: () -> Unit,
    onGrid: () -> Unit,
    onChange: (HudConfig) -> Unit,
    onSave: () -> Unit
) {
    val label = listOf("Scale", "Tilt", "Horizontal", "Vertical")[field]
    val value = when (field) {
        0 -> draft.projectionScale
        1 -> draft.projectionTilt
        2 -> draft.projectionX
        else -> draft.projectionY
    }
    val range = when (field) {
        0 -> 0.85f..1f
        1 -> -5f..5f
        else -> -0.08f..0.08f
    }
    val displayValue = if (field == 1) "${value.toInt()}°" else "${(value * 100).toInt()}%"
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onField, modifier = Modifier.width(104.dp).heightIn(min = 48.dp),
                color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("$label $displayValue ›", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                }
            }
            GlassRangeSlider(value = value, valueRange = range, accent = ElectricCyan,
                modifier = Modifier.weight(1f), onValueChange = {
                    onChange(when (field) {
                        0 -> draft.copy(projectionScale = HudProjectionPolicy.scale(it))
                        1 -> draft.copy(projectionTilt = HudProjectionPolicy.tilt(it))
                        2 -> draft.copy(projectionX = HudProjectionPolicy.offset(it))
                        else -> draft.copy(projectionY = HudProjectionPolicy.offset(it))
                    })
                })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val actions = listOf(
                (if (grid) "Grid on" else "Grid") to onGrid,
                (if (draft.projectionVerticalFlip) "Flipped" else "Flip Y") to { onChange(draft.copy(projectionVerticalFlip = !draft.projectionVerticalFlip)) },
                "Reset" to { onChange(draft.copy(projectionScale = 1f, projectionTilt = 0f, projectionX = 0f, projectionY = 0f, projectionVerticalFlip = false)) },
                "Save" to onSave
            )
            actions.forEach { (name, action) ->
                Surface(onClick = action, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(name, color = ElectricCyan, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
        Text("Parked calibration · offsets limited to visible margins", color = TextSecondary,
            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InstrumentProfileEditor(
    profile: HudInstrumentProfile,
    landscape: Boolean,
    field: Int,
    onField: () -> Unit,
    onChange: (HudInstrumentProfile) -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text("LIVE PREVIEW · ${if (landscape) "LANDSCAPE" else "PORTRAIT"} · PARKED ONLY",
            color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(onClick = onField, modifier = Modifier.width(94.dp).heightIn(min = 48.dp),
                color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(listOf("Gauge size ›", "Placement ›", "Guidance ›")[field], color = ElectricCyan,
                        style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            if (field == 0) {
                GlassRangeSlider(value = profile.gaugeScale, onValueChange = { onChange(profile.copy(gaugeScale = CockpitSizing.hudScale(it))) },
                    valueRange = 0.85f..1.2f, accent = ElectricCyan, modifier = Modifier.weight(1f))
            } else {
                Surface(onClick = {
                    onChange(if (field == 1) profile.copy(gaugePosition = HudPosition.entries[(profile.gaugePosition.ordinal + 1) % HudPosition.entries.size])
                        else profile.copy(largeGuidance = !profile.largeGuidance))
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (field == 1) profile.gaugePosition.label else if (profile.largeGuidance) "Large arrow" else "Standard arrow",
                            color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val actions = listOf(
                (if (profile.focus) "Focus" else "Full") to { onChange(profile.copy(focus = !profile.focus)) },
                "Reset" to onReset, "Save" to onSave
            )
            actions.forEach { (label, action) ->
                Surface(onClick = action, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    color = Color(0x66101722), shape = RoundedCornerShape(12.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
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
    isNavigating: Boolean,
    headingDegrees: Int,
    accent: Color,
    instrumentScale: Float,
    showCompass: Boolean,
    instruments: HudInstrumentProfile,
    showEta: Boolean,
    showJourneyProgress: Boolean,
    speedAccent: Color,
    warningLabel: String,
    glowIntensity: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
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
            val compactPanel = availableHeight < 300.dp
            if (availableHeight > availableWidth) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = when (instruments.gaugePosition) {
                        HudPosition.LEFT -> Alignment.Start
                        HudPosition.CENTER -> Alignment.CenterHorizontally
                        HudPosition.RIGHT -> Alignment.End
                    }
                ) {
                    val gaugeSize = minOf(availableWidth * 0.90f, availableHeight * 0.48f,
                        minOf(availableWidth * 0.76f, availableHeight * 0.40f) * instrumentScale)
                    Box(
                        modifier = Modifier.size(gaugeSize).aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        HudSpeedometerGauge(speed, maxSpeed, unitLabel, speedAccent, instrumentScale = instrumentScale, warningLabel = warningLabel, glowIntensity = glowIntensity)
                    }
                    ArcGaugeTelemetryPanel(
                        telemetry = telemetry,
                        headingDegrees = headingDegrees,
                        isNavigating = isNavigating,
                        accent = accent,
                        compact = compactPanel, showCompass = showCompass, focus = instruments.focus,
                        largeGuidance = instruments.largeGuidance, showEta = showEta, showJourneyProgress = showJourneyProgress,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    val right = instruments.gaugePosition == HudPosition.RIGHT
                    val gauge: @Composable () -> Unit = {
                        Box(Modifier.weight(0.44f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            HudSpeedometerGauge(speed, maxSpeed, unitLabel, speedAccent, instrumentScale = instrumentScale, warningLabel = warningLabel, glowIntensity = glowIntensity)
                        }
                    }
                    val guidance: @Composable () -> Unit = {
                        ArcGaugeTelemetryPanel(
                            telemetry = telemetry, headingDegrees = headingDegrees, isNavigating = isNavigating,
                            accent = accent, compact = compactPanel, showCompass = showCompass, focus = instruments.focus,
                            largeGuidance = instruments.largeGuidance, showEta = showEta, showJourneyProgress = showJourneyProgress,
                            modifier = Modifier.weight(0.56f).fillMaxHeight().padding(top = 8.dp, bottom = 8.dp)
                        )
                    }
                    if (right) { guidance(); gauge() } else { gauge(); guidance() }
                }
            }
        }
    }
}
@Composable
private fun ArcGaugeTelemetryPanel(
    telemetry: VehicleTelemetry,
    headingDegrees: Int,
    isNavigating: Boolean,
    accent: Color,
    compact: Boolean = false,
    showCompass: Boolean = true,
    focus: Boolean = false,
    largeGuidance: Boolean = false,
    showEta: Boolean = true,
    showJourneyProgress: Boolean = true,
    modifier: Modifier = Modifier
) {
    val distanceValue = telemetry.tripDistanceKm.takeIf { it > 0f }?.let {
        String.format(java.util.Locale.getDefault(), "%.1f", it)
    } ?: "--"
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 12.dp, Alignment.CenterVertically)
    ) {
        if (!focus) Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)
        ) {
            if (!compact) Row(modifier = Modifier.fillMaxWidth()) {
                ArcGaugeMetric("TOP SPEED", if (telemetry.isTripActive) telemetry.tripTopSpeedKmh.toString() else "--", "km/h", accent, Modifier.weight(1f))
                ArcGaugeMetric("AVG SPEED", if (telemetry.isTripActive) "%.1f".format(telemetry.tripAverageSpeedKmh) else "--", "km/h", accent, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                ArcGaugeMetric("TRIP DIST", distanceValue, "km", accent, Modifier.weight(1f))
                if (showCompass) ArcGaugeMetric("HEADING",
                    if (telemetry.hasLiveTravelBearing) "${telemetry.headingCardinal} ${headingDegrees}°" else "—", "", accent, Modifier.weight(1f))
            }
        }
        val turnMeters = telemetry.nextTurnDistanceLabel
            .replace(",", "")
            .filter { it.isDigit() || it == '.' }
            .toFloatOrNull()
            ?.let { if (telemetry.nextTurnDistanceLabel.contains("km", ignoreCase = true)) it * 1000f else it }
        val pulseEnabled = !LocalAuvionyxMotion.current.reducedMotion && isNavigating && turnMeters != null && turnMeters < 200f
        val pulse = if (pulseEnabled) androidx.compose.animation.core.rememberInfiniteTransition(label = "hudTurnPulse")
            .animateFloat(
                initialValue = 1f,
                targetValue = 1.10f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(750),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "hudTurnArrowScale"
            ).value else 1f
        Surface(
            modifier = Modifier.fillMaxWidth().wrapContentHeight(),
            color = Color.Black.copy(alpha = 0.66f),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    maneuverIcon(telemetry.nextTurnInstruction, isNavigating),
                    contentDescription = "Next turn",
                    tint = accent,
                    modifier = Modifier.size(if (compact) 36.dp else if (largeGuidance) 56.dp else 44.dp).graphicsLayer {
                        val scale = if (pulseEnabled) pulse else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNavigating) telemetry.nextTurnDistanceLabel.takeUnless { it.isBlank() || it == "--" } ?: "GUIDANCE" else "READY",
                        color = accent,
                        style = if (compact) MaterialTheme.typography.titleMedium else if (largeGuidance) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = if (isNavigating) telemetry.nextTurnInstruction else "NO ACTIVE ROUTE",
                        color = GlassWhite,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isNavigating && telemetry.isLiveGpsActive && !telemetry.isLocationFallback && !compact)
                        com.example.ui.components.LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
                    if (isNavigating && !compact) {
                        val summary = hudJourneySummary(telemetry, showEta, showJourneyProgress)
                        if (summary.isNotBlank()) Text(summary, color = accent, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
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
    instrumentScale: Float = 1f,
    warningLabel: String = "",
    glowIntensity: Float = 0.85f
) {
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth, maxHeight, (if (landscape) 220.dp else 184.dp) * instrumentScale)
        if (diameter >= 48.dp) {
            Box(
                Modifier.size(diameter).background(
                    Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.96f), Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.76f))
                    ),
                    CircleShape
                ),
                contentAlignment = Alignment.Center
            ) {
                HudSpeedometerGauge(speed, maxSpeed, unitLabel, accent, compact = diameter < 160.dp, instrumentScale = instrumentScale, warningLabel = warningLabel, glowIntensity = glowIntensity)
            }
        } else {
            Text(if (speed < 0) "— $unitLabel" else "$speed $unitLabel", color = if (warningLabel.isNotBlank()) accent else GlassWhite, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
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
    Column(modifier = modifier.padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, color = GlassWhite, fontWeight = FontWeight.Bold, fontSize = 25.sp, maxLines = 1)
            if (unit.isNotBlank()) Text(unit, color = accent, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun hudJourneySummary(telemetry: VehicleTelemetry, showEta: Boolean, showProgress: Boolean): String =
    listOfNotNull(
        telemetry.etaTimeLabel.takeIf { showEta && it.isNotBlank() && it != "--:--" }?.let { "ETA $it" },
        telemetry.remainingDistanceKm.takeIf { showProgress && it.isFinite() && it > 0f }?.let { formatNavigationDistance(it) }
    ).joinToString(" · ")

@Composable
private fun HudMapGuidance(
    telemetry: VehicleTelemetry,
    isNavigating: Boolean,
    hasGps: Boolean,
    accent: Color,
    focus: Boolean = false,
    largeGuidance: Boolean = false,
    showEta: Boolean = true,
    showJourneyProgress: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("hud_live_map_panel"),
        color = Color(0xB303070C),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = maneuverIcon(telemetry.nextTurnInstruction, isNavigating),
                contentDescription = "Next maneuver",
                tint = accent,
                modifier = Modifier.size(if (largeGuidance) 48.dp else 36.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isNavigating) telemetry.nextTurnDistanceLabel.takeUnless { it.isBlank() || it == "--" } ?: "GUIDANCE" else if (hasGps) "READY" else "WAITING FOR GPS",
                    color = GlassWhite, fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold, fontSize = if (largeGuidance) 28.sp else 24.sp, maxLines = 1
                )
                Text(
                    text = if (isNavigating) telemetry.nextTurnInstruction.ifBlank { telemetry.nextTurnRoad } else "NO ACTIVE ROUTE",
                    color = GlassWhite, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (isNavigating) {
                    if (hasGps) com.example.ui.components.LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
                    val summary = listOfNotNull(
                        hudJourneySummary(telemetry, showEta, showJourneyProgress).takeIf { it.isNotBlank() },
                        telemetry.destinationLabel.takeIf { !focus && it.isNotBlank() }?.let { "TO $it" }
                    ).joinToString(" · ")
                    if (summary.isNotBlank()) Text(summary, color = accent, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun HudSpeedometerGauge(
    speed: Int,
    maxSpeed: Int,
    unitLabel: String,
    accent: Color,
    compact: Boolean = false,
    instrumentScale: Float = 1f,
    warningLabel: String = "",
    glowIntensity: Float = 0.85f
) {
    val boxSize = (if (compact) 140.dp else 220.dp) * instrumentScale
    val speedGlow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = 0.20f + (speed.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f) * 0.48f,
        animationSpec = androidx.compose.animation.core.tween(if (LocalAuvionyxMotion.current.reducedMotion) 0 else 250),
        label = "speedReactiveArcGlow"
    )
    BoxWithConstraints(
        modifier = Modifier.testTag("hud_speedometer").size(boxSize),
        contentAlignment = Alignment.Center
    ) {
        val diameter = minOf(maxWidth, maxHeight)
        val digits = if (speed < 0) "—" else speed.toString()
        val fontSize = com.example.ui.components.fitSpeedNumerals(diameter.value, digits.length,
            androidx.compose.ui.platform.LocalDensity.current.fontScale, true).sp
        Canvas(modifier = Modifier.size(diameter)) {
            val stroke = if (compact) 4.dp.toPx() else 6.dp.toPx()
            val inset = stroke / 2f + 4.dp.toPx()
            if (size.width <= inset * 2 || size.height <= inset * 2) return@Canvas
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val sweepTotal = 250f
            val startAngle = 145f
            val fraction = (speed.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f)
            val radius = arcSize.width / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f

            drawArc(
                color = GlassWhite.copy(alpha = 0.13f * glowIntensity),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent.copy(alpha = speedGlow * glowIntensity),
                startAngle = startAngle,
                sweepAngle = sweepTotal * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke + 8.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = startAngle,
                sweepAngle = sweepTotal * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            for (i in 0..20) {
                val angle = (startAngle + sweepTotal * i / 20f) * PI / 180.0
                val outer = (radius - stroke).coerceAtLeast(0f)
                val inner = (outer - (if (i % 5 == 0) 6.dp else 3.dp).toPx()).coerceAtLeast(0f)
                drawLine(GlassWhite.copy(alpha = (if (i % 5 == 0) 0.40f else 0.18f) * glowIntensity),
                    Offset(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner),
                    Offset(cx + cos(angle).toFloat() * outer, cy + sin(angle).toFloat() * outer),
                    strokeWidth = 1.dp.toPx())
            }
            if (speed < 0) return@Canvas
            val tipAngleRad = (startAngle + sweepTotal * fraction) * (PI / 180.0)
            val tipCenter = Offset(
                cx + cos(tipAngleRad).toFloat() * radius,
                cy + sin(tipAngleRad).toFloat() * radius
            )
            drawCircle(color = GlassWhite, radius = 3.dp.toPx(), center = tipCenter)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = digits,
                maxLines = 1,
                softWrap = false,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                color = if (warningLabel.isNotBlank()) accent else GlassWhite
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            if (warningLabel.isNotBlank()) Text(warningLabel, color = accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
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
            com.example.ui.components.MediaArtworkTile(
                externalArtwork, track, isExternalSessionActive, accent, 10.dp, Modifier.size(44.dp))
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
                    text = if (speed < 0) "—" else speed.toString(),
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
