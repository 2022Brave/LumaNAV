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
import com.example.core.cockpit.AdaptiveDashboardLayout
import com.example.core.cockpit.LocalCockpitAdaptation
import com.example.core.cockpit.ProjectionGuidancePolicy
import com.example.core.performance.LocalDisplayPerformance
import com.example.data.model.AuvionyxModule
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
    val showMedia = mediaState.hasCockpitMedia && !idle
    val dock = if (wide || idle) 0 else 64
    Box(modifier.fillMaxSize().background(Color.Black).testTag("drive_layout_GLASS")) {
        mapSlot(wide to (dock + if (showMedia) 104 else 12))
        BoxWithConstraints(Modifier.fillMaxSize().displayCutoutPadding().statusBarsPadding()
            .navigationBarsPadding().padding(bottom = dock.dp).padding(8.dp)) {
            val expandedWindow = AdaptiveDashboardLayout.isExpanded(maxWidth.value, maxHeight.value)
            val compact = maxHeight < 340.dp || maxWidth < 340.dp
            val canExpandMedia = !restricted && !compact && !mapsPulse.isNavigating
            val expanded = canExpandMedia && mediaExpanded
            val mediaHeight by animateDpAsState(
                targetValue = if (expanded) 94.dp else 52.dp,
                animationSpec = if (reduced || constrained || restricted) tween(0) else LumaMotion.IslandSpring,
                label = "driveMedia"
            )
            val size = if (compact) 74.dp else 92.dp
            // On a large window, keep the central map clear and distribute controls
            // across opposite corners. Compact head units retain the existing layout.
            val speedAlignment = if (expandedWindow) Alignment.BottomEnd else Alignment.TopStart
            GalleryPanel(Modifier.align(speedAlignment).width(size)
                .height(size + if (resolved.speedLimitDisplay != null) 20.dp else 0.dp)
                .lumaContinuityChrome(continuity, wide), glass = true, radius = 18.dp) {
                GallerySpeed(resolved, telemetry, liveSpeed, speedAccent,
                    settings.hudConfig.driveAnalogSpeedometer,
                    onOpenHud = { onSelectModule(AuvionyxModule.HUD) }, modifier = Modifier.fillMaxSize())
            }
            GuidanceBanner(settings, telemetry, mapsPulse, resolved, compact,
                { onSelectModule(AuvionyxModule.MAPS) },
                (if (expandedWindow) Modifier.align(Alignment.TopStart).widthIn(max = 480.dp)
                 else Modifier.align(Alignment.TopStart).padding(start = size + 6.dp, end = 52.dp)
                    .widthIn(max = 380.dp)).lumaContinuityChrome(continuity, wide))
            if (showMedia) DriveMediaIsland(
                state = mediaState, accent = ElectricCyan, expanded = expanded,
                canExpand = canExpandMedia, onExpand = { mediaExpanded = !mediaExpanded },
                onOpenMusic = { onSelectModule(AuvionyxModule.MUSIC) },
                onPrevious = onPrevious, onPlayPause = onPlayPause, onNext = onNext,
                modifier = Modifier.align(if (expandedWindow) Alignment.BottomStart else Alignment.BottomCenter)
                    .widthIn(max = if (expandedWindow) 440.dp else 410.dp).fillMaxWidth().height(mediaHeight)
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
    live: Boolean, accent: Color, analog: Boolean,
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
    }
}

@Composable
internal fun GuidanceBanner(settings: AuvionyxSettingsState, telemetry: VehicleTelemetry,
    mapsPulse: MapsAndPulseState, resolved: ResolvedCockpitDisplay, compact: Boolean,
    onOpenMaps: () -> Unit, modifier: Modifier) {
    GalleryPanel(modifier, glass = true, radius = 16.dp) {
        if (mapsPulse.isNavigating) {
            GalleryGuidance(settings, telemetry, mapsPulse, resolved, compact, onOpenMaps,
                Modifier.fillMaxWidth().padding(4.dp))
        } else {
            val label = when {
                mapsPulse.hasArrived -> "Destination reached"
                mapsPulse.routeRequested -> mapsPulse.navigationSourceLabel
                mapsPulse.confirmedDestination != null -> "Resume guidance"
                else -> "Search destination"
            }
            Text(label.orEmpty(), color = GlassWhite, style = MaterialTheme.typography.titleSmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onOpenMaps).heightIn(min = 48.dp).padding(12.dp))
        }
    }
}

@Composable
private fun GalleryGuidance(settings: AuvionyxSettingsState, telemetry: VehicleTelemetry,
    mapsPulse: MapsAndPulseState, resolved: ResolvedCockpitDisplay, compact: Boolean,
    onOpenMaps: () -> Unit, modifier: Modifier = Modifier) {
    val instruction = telemetry.nextTurnInstruction.ifBlank { resolved.nextTurnRoad }
    val following = if (mapsPulse.isExternalGoogleMapsSyncActive) ""
        else instruction.substringAfter(" · then in ", "")
    val primary = if (following.isEmpty()) instruction else instruction.substringBefore(" · then in ")
    val guidance = ProjectionGuidancePolicy.resolve(mapsPulse.isNavigating,
        mapsPulse.isExternalGoogleMapsSyncActive, mapsPulse.navigationSourceLabel,
        instruction, resolved.nextTurnDistance)
    Column(modifier.clickable(onClick = onOpenMaps).padding(horizontal = 5.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (guidance.showManeuver) Icon(maneuverIcon(primary), "Next manoeuvre",
                tint = ElectricCyan, modifier = Modifier.size(if (compact) 28.dp else 38.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                guidance.distance?.let { Text(it, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, color = ElectricCyan, maxLines = 1) }
                Text(if (guidance.showManeuver) primary else guidance.status,
                    color = GlassWhite, style = if (compact) MaterialTheme.typography.bodyMedium
                    else MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (mapsPulse.isExternalGoogleMapsSyncActive && guidance.showManeuver && !compact)
                    Text(guidance.status, color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (guidance.showManeuver && following.isNotEmpty()) {
            Text("Then in $following", color = ElectricCyan,
                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
