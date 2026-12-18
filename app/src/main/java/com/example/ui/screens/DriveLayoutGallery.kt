package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.cockpit.DriveLayoutPolicy
import com.example.core.cockpit.LocalCockpitAdaptation
import com.example.core.cockpit.ProjectionGuidancePolicy
import com.example.core.performance.LocalDisplayPerformance
import com.example.data.model.AuvionyxModule
import com.example.data.model.DriveLayoutStyle
import com.example.data.model.VehicleTelemetry
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.DriveMediaIsland
import com.example.ui.components.LaneGuidanceStrip
import com.example.ui.components.LumaMotion
import com.example.ui.components.formatNavigationDistance
import com.example.ui.components.lumaContinuityChrome
import com.example.ui.components.maneuverIcon
import com.example.ui.components.opticalGlass
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MapsAndPulseState
import com.example.viewmodel.MediaPlayerState

/**
 * The gallery owns presentation only. Exactly one movable map slot is placed
 * in a split or immersive container; no screenshots, duplicate maps, or
 * independent route/maneuver state. Each style adapts to actual constraints.
 */
@Composable
internal fun DriveLayoutGallery(
    mapSlot: @Composable (Pair<Boolean, Int>) -> Unit,
    wide: Boolean,
    idle: Boolean,
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mediaState: MediaPlayerState,
    mapsPulse: MapsAndPulseState,
    resolved: ResolvedCockpitDisplay,
    onSelectModule: (AuvionyxModule) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    continuity: State<Float>,
    onSelectDriveLayout: (DriveLayoutStyle) -> Unit,
    onDriveMenuVisibilityChanged: (Boolean) -> Unit
) {
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val perf = LocalDisplayPerformance.current
    val restricted = LocalCockpitAdaptation.current.drivingRestricted
    val constrained = perf.batterySaver || perf.thermalStatus >= 2 || perf.decision.mapFps <= 30
    val liveSpeed = telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed
    val overspeed = liveSpeed && settings.overspeedThresholdKmh > 0 &&
        telemetry.speedKmh > settings.overspeedThresholdKmh
    val speedAccent = if (overspeed) Color(0xFFFF2A4B) else ElectricCyan
    var mediaExpanded by remember { mutableStateOf(false) }
    BoxWithConstraints(
        modifier.fillMaxSize().background(Color.Black)
            .displayCutoutPadding().statusBarsPadding().navigationBarsPadding()
            // Portrait Drive is behind the root dock. Reserve its touch area.
            .padding(bottom = if (wide || idle) 0.dp else 64.dp)
            .testTag("drive_layout_${settings.driveLayout.name}")
    ) {
        val canExpandMedia = !restricted && maxHeight >= 360.dp && maxWidth >= 320.dp
        val expanded = canExpandMedia && mediaExpanded
        val mediaHeight by animateDpAsState(
            targetValue = if (expanded) 94.dp else 58.dp,
            animationSpec = if (reduced || constrained || restricted) tween(0) else LumaMotion.IslandSpring,
            label = "driveGalleryMedia"
        )
        Column(Modifier.fillMaxSize().padding(if (idle) 0.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val style = DriveLayoutPolicy.effective(settings.driveLayout, maxWidth.value, maxHeight.value)
                val side = DriveLayoutPolicy.sideBySide(wide, maxWidth.value, maxHeight.value)
                val studioWidth = maxWidth
                val studioHeight = maxHeight
                val compact = studioHeight < 300.dp || studioWidth < 340.dp

                val speed: @Composable (Modifier, Boolean, Boolean) -> Unit = { m, analog, sport ->
                    GallerySpeed(resolved, telemetry, liveSpeed, speedAccent, analog, sport,
                        onOpenHud = { onSelectModule(AuvionyxModule.HUD) }, modifier = m)
                }
                val guidance: @Composable (Modifier, Boolean) -> Unit = { m, tight ->
                    GalleryGuidance(settings, telemetry, mapsPulse, resolved, tight,
                        onOpenMaps = { onSelectModule(AuvionyxModule.MAPS) }, modifier = m)
                }
                val map: @Composable (Modifier, Int) -> Unit = { m, attribution ->
                    Box(m.clip(RoundedCornerShape(if (idle) 0.dp else 16.dp))
                        .testTag("drive_gallery_map")) {
                        val lowerPicker = style == DriveLayoutStyle.HORIZON || style == DriveLayoutStyle.GLASS
                        mapSlot(wide to (if (lowerPicker && !idle) maxOf(attribution, 64) else attribution))
                        val pickerAlignment = when {
                            lowerPicker -> Alignment.BottomEnd
                            style == DriveLayoutStyle.ZEN -> Alignment.TopEnd
                            else -> Alignment.CenterEnd
                        }
                        if (!idle) DriveLayoutQuickPicker(settings.driveLayout, onSelectDriveLayout,
                            Modifier.align(pickerAlignment).padding(8.dp),
                            onMenuVisibilityChanged = onDriveMenuVisibilityChanged)
                    }
                }
                when (style) {
                    DriveLayoutStyle.ARC, DriveLayoutStyle.SPORT -> {
                        val sport = style == DriveLayoutStyle.SPORT
                        val instrumentFraction = DriveLayoutPolicy.speedWidthFraction(style)
                        val instruments: @Composable (Modifier) -> Unit = { m ->
                            GalleryPanel(m.lumaContinuityChrome(continuity, wide), glass = false,
                                radius = if (sport) 16.dp else 24.dp) {
                                Column(Modifier.fillMaxSize().padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    speed(Modifier.fillMaxWidth().weight(1f),
                                        !sport && settings.hudConfig.driveAnalogSpeedometer, sport)
                                    if (sport && !compact && telemetry.isTripActive) {
                                        val tripDistance = if (settings.useMetricUnits) "${"%.1f".format(telemetry.tripDistanceKm)} km"
                                            else "${"%.1f".format(telemetry.tripDistanceKm * .621371)} mi"
                                        val average = if (settings.useMetricUnits) "${"%.0f".format(telemetry.tripAverageSpeedKmh)} km/h"
                                            else "${"%.0f".format(telemetry.tripAverageSpeedKmh * .621371)} mph"
                                        Text("Trip $tripDistance  ·  Avg $average", color = TextSecondary,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp))
                                    }
                                    guidance(Modifier.fillMaxWidth(), compact)
                                }
                            }
                        }
                        if (side) {
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!sport) instruments(Modifier.weight(instrumentFraction).fillMaxHeight())
                                map(Modifier.weight(1f - instrumentFraction).fillMaxHeight(), 6)
                                if (sport) instruments(Modifier.weight(instrumentFraction).fillMaxHeight())
                            }
                        } else {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (sport) {
                                    // Sport gives the numeral and speed band their own row;
                                    // the map remains a full-width live region below it.
                                    instruments(Modifier.fillMaxWidth()
                                        .height((studioHeight * .43f).coerceIn(156.dp, 252.dp)))
                                } else {
                                    // Arc uses a large left-hand dial beside turn guidance.
                                    GalleryPanel(Modifier.fillMaxWidth()
                                        .height((studioHeight * .36f).coerceIn(120.dp, 218.dp))
                                        .lumaContinuityChrome(continuity, wide), glass = false) {
                                        Row(Modifier.fillMaxSize().padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            speed(Modifier.weight(.43f).fillMaxHeight(),
                                                settings.hudConfig.driveAnalogSpeedometer, false)
                                            guidance(Modifier.weight(.57f), true)
                                        }
                                    }
                                }
                                map(Modifier.fillMaxWidth().weight(1f), 6)
                            }
                        }
                    }
                    DriveLayoutStyle.GLASS -> {
                        val pod = minOf(studioHeight * .48f, studioWidth * .42f, 200.dp)
                            .coerceAtLeast(92.dp)
                        map(Modifier.fillMaxSize(), 8)
                        GalleryPanel(Modifier.align(Alignment.TopEnd).padding(8.dp)
                            .width(if (side) (studioWidth * .55f).coerceAtMost(420.dp)
                                else (studioWidth - 16.dp).coerceAtLeast(0.dp))
                            .lumaContinuityChrome(continuity, wide), glass = true) {
                            guidance(Modifier.fillMaxWidth().padding(8.dp), compact)
                        }
                        GalleryPanel(Modifier.align(Alignment.BottomStart).padding(8.dp)
                            .size(pod).lumaContinuityChrome(continuity, wide), glass = true) {
                            speed(Modifier.fillMaxSize().padding(4.dp),
                                settings.hudConfig.driveAnalogSpeedometer, false)
                        }
                    }
                    // Horizon places its continuous instrument ribbon above the
                    // map; Zen places a flat minimal ribbon below the map view.
                    DriveLayoutStyle.HORIZON, DriveLayoutStyle.ZEN, DriveLayoutStyle.PRECISION -> {
                        val zen = style == DriveLayoutStyle.ZEN
                        val ribbonHeight = (if (compact) 112.dp else 124.dp)
                            .coerceAtMost((studioHeight - 64.dp).coerceAtLeast(64.dp))
                        val ribbonWidth = (studioWidth * .33f).coerceIn(86.dp, 182.dp)
                        // Keep attribution inside the exposed map even for a lower ribbon.
                        map(Modifier.fillMaxSize(), if (zen) ribbonHeight.value.toInt() + 14 else 6)
                        GalleryPanel(Modifier.align(if (zen) Alignment.BottomCenter else Alignment.TopCenter)
                            .padding(6.dp).fillMaxWidth().height(ribbonHeight)
                            .lumaContinuityChrome(continuity, wide), glass = false,
                            radius = if (zen) 12.dp else 22.dp, zen = zen) {
                            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                speed(Modifier.width(ribbonWidth).fillMaxHeight(), false, false)
                                Box(Modifier.width(1.dp).fillMaxHeight(.7f).background(Color(0xFF34434A)))
                                guidance(Modifier.weight(1f), true)
                            }
                        }
                    }
                }
            }
            if (mediaState.hasCockpitMedia) DriveMediaIsland(
                state = mediaState, accent = ElectricCyan, expanded = expanded,
                canExpand = canExpandMedia, onExpand = { mediaExpanded = !mediaExpanded },
                onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
                onPrevious = onPrevious, onPlayPause = onPlayPause, onNext = onNext,
                modifier = Modifier.fillMaxWidth().height(mediaHeight)
            )
        }
    }
}

@Composable
private fun GalleryPanel(modifier: Modifier, glass: Boolean, radius: Dp = 24.dp,
    zen: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    val base = if (zen) Color(0xF2050809) else Color(0xED0A1013)
    // Native backdrop access is already API/quality guarded. The lower-cost
    // fallback intentionally uses a restrained gradient, not captured map pixels.
    val surface = modifier.clip(shape).background(
        if (glass) Brush.verticalGradient(listOf(Color(0xD9081116), Color(0xB5101C22), Color(0xE0091115)))
        else Brush.verticalGradient(listOf(base, Color(0xF0080C0F))))
    Box(surface.then(if (glass) Modifier.opticalGlass(radius, GlassWhite, allowNativeBackdrop = true)
        else Modifier).border(.8.dp, GlassWhite.copy(alpha = if (glass) .30f else .14f), shape),
        content = content)
}

@Composable
private fun GallerySpeed(resolved: ResolvedCockpitDisplay, telemetry: VehicleTelemetry,
    live: Boolean, accent: Color, analog: Boolean, sport: Boolean,
    onOpenHud: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        val limit = resolved.speedLimitDisplay?.takeIf { telemetry.hasTrustedMapPosition && it > 0 }
        if (limit != null) Text("LIMIT  $limit", color = GlassWhite,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.clip(CircleShape).border(1.dp, Color(0xFFEF4959), CircleShape)
                .padding(horizontal = 7.dp, vertical = 2.dp), maxLines = 1, softWrap = false)
        PrecisionSpeedInstrument(speed = resolved.speedDisplay, maxSpeed = resolved.maxSpeed,
            unit = resolved.unitLabel, live = live, heading = resolved.headingCardinal,
            status = telemetry.speedQualityLabel, accent = accent, onOpenHud = onOpenHud,
            analog = analog, modifier = Modifier.fillMaxWidth().weight(1f))
        if (sport) {
            val filled = if (live) (resolved.speedDisplay.toFloat() /
                resolved.maxSpeed.coerceAtLeast(1) * 12).toInt().coerceIn(0, 12) else 0
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(12) { i -> Box(Modifier.weight(1f).height(4.dp)
                    .clip(CircleShape).background(if (i < filled) accent else Color(0xFF29343A))) }
            }
        }
    }
}

@Composable
private fun GalleryGuidance(settings: AuvionyxSettingsState, telemetry: VehicleTelemetry,
    mapsPulse: MapsAndPulseState, resolved: ResolvedCockpitDisplay, compact: Boolean,
    onOpenMaps: () -> Unit, modifier: Modifier = Modifier) {
    val instruction = telemetry.nextTurnInstruction.ifBlank { resolved.nextTurnRoad }
    val guidance = ProjectionGuidancePolicy.resolve(mapsPulse.isNavigating,
        mapsPulse.isExternalGoogleMapsSyncActive, mapsPulse.navigationSourceLabel,
        instruction, resolved.nextTurnDistance)
    Column(modifier.clickable(onClick = onOpenMaps).padding(horizontal = 5.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (guidance.showManeuver) Icon(maneuverIcon(instruction), "Next manoeuvre",
                tint = ElectricCyan, modifier = Modifier.size(if (compact) 28.dp else 38.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                guidance.distance?.let { Text(it, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, color = ElectricCyan, maxLines = 1) }
                Text(if (guidance.showManeuver) instruction else guidance.status,
                    color = GlassWhite, style = if (compact) MaterialTheme.typography.bodyMedium
                    else MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (mapsPulse.isExternalGoogleMapsSyncActive && guidance.showManeuver && !compact)
                    Text(guidance.status, color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val compactSource = guidance.status.takeIf {
            compact && mapsPulse.isExternalGoogleMapsSyncActive && guidance.showManeuver }
        if (mapsPulse.isNavigating && (resolved.remainingKm > 0f || resolved.etaLabel != "--:--" ||
            resolved.remainingMinutes > 0 || compactSource != null)) {
            val distance = resolved.remainingKm.takeIf { it > 0f }?.let {
                if (settings.useMetricUnits) formatNavigationDistance(it) else "%.1f mi".format(it * .621371f)
            }
            val summary = listOfNotNull(compactSource, distance,
                resolved.remainingMinutes.takeIf { it > 0 }?.let { "$it min" },
                resolved.etaLabel.takeIf { it != "--:--" }?.let { "ETA $it" }).joinToString("  ·  ")
            Text(summary, color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!compact && mapsPulse.isNavigating && !mapsPulse.isExternalGoogleMapsSyncActive &&
            telemetry.hasTrustedMapPosition && guidance.showManeuver) {
            LaneGuidanceStrip(telemetry.nextTurnLanes, ElectricCyan)
        }
    }
}
