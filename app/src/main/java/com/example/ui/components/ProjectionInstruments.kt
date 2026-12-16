package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.cockpit.RouteRibbonGeometry
import com.example.core.cockpit.ProjectionGuidancePolicy
import com.example.data.model.VehicleTelemetry
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

@Composable
internal fun ProjectionSpeed(speed: Int, unit: String, accent: Color, warning: String,
    scale: Float, arcMaximum: Int?, glow: Float, modifier: Modifier = Modifier, status: String? = null) {
    BoxWithConstraints(modifier.testTag("hud_speedometer"), contentAlignment = Alignment.Center) {
        val digits = if (speed >= 0) speed.toString() else "—"
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val fit = ProjectionGaugeFit.maximumFont(maxWidth.value, maxHeight.value, arcMaximum != null,
            warning.isNotBlank() || speed < 0)
        val textSize = minOf(fit, fit * 0.95f * scale.coerceIn(0.85f, 1.2f)) / fontScale
        val numberSize = textSize.coerceAtLeast(12f).sp
        val arcDiameter = minOf(maxWidth, maxHeight)
        // Capture the constraints in the Box scope before entering ColumnScope.
        val showSpeedStatus = maxHeight >= 100.dp
        if (arcMaximum != null && arcDiameter >= 64.dp) Canvas(Modifier.size(arcDiameter)) {
            val stroke = (arcDiameter.value * 0.032f).coerceIn(4.5f, 10f).dp.toPx()
            val inset = stroke * 1.7f
            val diameter = size.width - 2 * inset
            if (diameter <= 0f) return@Canvas
            if (glow > 0f) drawArc(accent.copy(alpha = 0.12f * glow), 145f, 250f, false,
                Offset(inset, inset), Size(diameter, diameter), style = Stroke(stroke * 2.2f, cap = StrokeCap.Round))
            drawArc(accent.copy(alpha = 0.68f), 145f, 250f, false, Offset(inset, inset),
                Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
            val outer = diameter / 2f - stroke * 1.25f
            for (index in 0..20) {
                val radians = Math.toRadians(145.0 + 250.0 * index / 20.0)
                val dx = cos(radians).toFloat()
                val dy = sin(radians).toFloat()
                val inner = outer - stroke * if (index % 5 == 0) 1.35f else 0.65f
                if (inner > 0f) drawLine(accent.copy(alpha = if (index % 5 == 0) 0.82f else 0.42f),
                    Offset(center.x + dx * inner, center.y + dy * inner),
                    Offset(center.x + dx * outer, center.y + dy * outer),
                    strokeWidth = if (index % 5 == 0) 1.6.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round)
            }
            if (speed > 0) {
                val sweep = 250f * (speed.toFloat() / arcMaximum).coerceIn(0f, 1f)
                drawArc(accent.copy(alpha = 0.30f * glow), 145f, sweep, false, Offset(inset, inset),
                    Size(diameter, diameter), style = Stroke(stroke * 3f, cap = StrokeCap.Round))
                drawArc(accent, 145f, sweep, false, Offset(inset, inset), Size(diameter, diameter),
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(digits, color = accent, fontFamily = SpaceGroteskFontFamily, fontWeight = FontWeight.Bold,
                fontSize = numberSize, lineHeight = numberSize, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum", shadow = if (glow > 0f)
                    Shadow(accent.copy(alpha = 0.5f * glow), Offset.Zero, 9f * glow) else null))
            Text(unit, color = accent, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (warning.isBlank() && speed < 0 && status != null && showSpeedStatus)
                Text(status, color = accent.copy(alpha = 0.82f), fontSize = 10.sp, maxLines = 1)
            if (warning.isNotBlank()) Text(warning, color = accent, fontSize = 10.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun ProjectionGuidance(telemetry: VehicleTelemetry, navigating: Boolean, accent: Color,
    large: Boolean, context: Boolean, modifier: Modifier = Modifier,
    externalGuidance: Boolean = false, sourceLabel: String? = null) {
    BoxWithConstraints(modifier.testTag("hud_live_map_panel"), contentAlignment = Alignment.Center) {
        val availableHeight = maxHeight
        val availableWidth = maxWidth
        val compact = availableHeight < 140.dp || availableWidth < 140.dp
        // Landscape/short portrait panels need a horizontal instruction strip rather
        // than stacking a tall arrow above text. Reserve width for two readable lines.
        val horizontal = availableWidth >= 220.dp && availableHeight < 180.dp
        val arrowSize = if (horizontal) minOf(availableWidth * 0.24f, availableHeight * 0.75f, 84.dp)
            else minOf(availableWidth * 0.68f, availableHeight * (if (compact) 0.36f else 0.40f),
                if (large) 148.dp else 120.dp)
        val distance = telemetry.nextTurnDistanceLabel.takeUnless { it.isBlank() || it == "--" }
        val fullInstruction = telemetry.nextTurnInstruction.ifBlank { telemetry.nextTurnRoad }
        // Native lookahead is appended by the route engine. Keep the immediate
        // maneuver visually primary; never split third-party notification text.
        val instruction = if (externalGuidance) fullInstruction else fullInstruction.substringBefore(" · then ")
        val following = if (externalGuidance) "" else fullInstruction.substringAfter(" · then ", "")
        val presentation = ProjectionGuidancePolicy.resolve(navigating, externalGuidance, sourceLabel, instruction, distance)
        val live = telemetry.hasTrustedMapPosition
        val arrow: @Composable () -> Unit = {
            Box(Modifier.size(arrowSize.coerceAtLeast(12.dp)), contentAlignment = Alignment.Center) {
                Icon(maneuverIcon(instruction, true), "Next maneuver", tint = accent,
                    modifier = Modifier.fillMaxSize())
                com.example.data.maps.ManeuverDirectionPolicy.roundaboutExit(instruction)?.let { exit ->
                    Text(exit.toString(), color = accent, fontWeight = FontWeight.Bold,
                        fontSize = (arrowSize.value * 0.23f).coerceIn(10f, 26f).sp)
                }
            }
        }
        val labels: @Composable (Modifier) -> Unit = { labelModifier ->
            val label = presentation.distance.orEmpty()
            val textWidth = if (horizontal) availableWidth - arrowSize - 10.dp else availableWidth
            val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val font = minOf(if (large) 56f else 48f,
                availableHeight.value * (if (horizontal) 0.36f else 0.23f),
                textWidth.value / (label.length.coerceAtLeast(3) * 0.60f)) / fontScale
            Column(labelModifier, horizontalAlignment = if (horizontal) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                if (label.isNotBlank()) Text(label, color = accent, fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold, fontSize = font.coerceAtLeast(12f).sp,
                    lineHeight = font.coerceAtLeast(12f).sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"))
                Text(instruction, color = accent.copy(alpha = 0.95f),
                    fontWeight = if (label.isBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = if (compact) 12.sp else if (label.isBlank()) 20.sp else 16.sp,
                    maxLines = if (availableHeight < 82.dp) 1 else 2, overflow = TextOverflow.Ellipsis,
                    textAlign = if (horizontal) TextAlign.Start else TextAlign.Center)
                if (following.isNotBlank() && live && availableHeight >= (if (horizontal) 110.dp else 190.dp)) {
                    Text("THEN  $following", color = accent.copy(alpha = .85f),
                        fontWeight = FontWeight.Medium, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        textAlign = if (horizontal) TextAlign.Start else TextAlign.Center)
                }
                if (following.isBlank() && !compact && live && availableHeight >= 220.dp) {
                    com.example.data.maps.RoadIdentityPolicy.shield(instruction)?.let { shield ->
                        Text(shield, color = accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    }
                }
                if (externalGuidance && availableHeight >= 110.dp) Text(presentation.status,
                    color = accent.copy(alpha = 0.76f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!externalGuidance && !live && availableHeight >= 110.dp) Text(telemetry.gpsQualityLabel,
                    color = accent, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!externalGuidance && context && live && !compact && availableHeight >= 220.dp)
                    LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
            }
        }
        if (presentation.showManeuver) {
            if (horizontal) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                arrow()
                labels(Modifier.weight(1f))
            } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                arrow()
                labels(Modifier.fillMaxWidth())
            }
        } else Text(if (navigating) presentation.status else if (live) "NO ACTIVE ROUTE" else "WAITING FOR GPS",
            color = accent, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
internal fun ProjectionClock(accent: Color) {
    val clock by produceState(initialValue = "") {
        while (true) {
            value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    Text(clock, color = accent, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold, maxLines = 1)
}

/** Non-navigation HUD uses measured trip data rather than an empty guidance slot. */
@Composable
internal fun ProjectionIdleTrip(telemetry: VehicleTelemetry, accent: Color,
    metric: Boolean, showCompass: Boolean, modifier: Modifier = Modifier) {
    val factor = if (metric) 1f else .621371f
    val distanceUnit = if (metric) "km" else "mi"
    val speedUnit = if (metric) "km/h" else "mph"
    val active = telemetry.isTripActive
    val values = listOf(
        "TRIP" to (if (active) String.format(Locale.getDefault(), "%.1f %s", telemetry.tripDistanceKm * factor, distanceUnit) else "—"),
        "AVERAGE" to (if (active) String.format(Locale.getDefault(), "%.0f %s", telemetry.tripAverageSpeedKmh * factor, speedUnit) else "—"),
        "TOP SPEED" to (if (active) "${(telemetry.tripTopSpeedKmh * factor).roundToInt()} $speedUnit" else "—"),
        "HEADING" to (if (telemetry.hasLiveTravelBearing && telemetry.hasTrustedMapPosition) "${telemetry.headingCardinal} ${telemetry.headingDegrees}°" else "—")
    )
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (maxHeight >= 96.dp) {
            val valueFontSize = if (maxHeight >= 160.dp) 28.sp else 19.sp
            val groups = values.take(if (showCompass) 4 else 3).chunked(2)
            Column(Modifier.fillMaxWidth(.88f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                groups.forEach { group ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.forEach { (label, value) ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(label, color = accent.copy(alpha = .90f), fontSize = 11.sp, maxLines = 1)
                                Text(value, color = accent, fontSize = valueFontSize,
                                    fontFamily = SpaceGroteskFontFamily, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (group.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProjectionJourney(telemetry: VehicleTelemetry, navigating: Boolean, showEta: Boolean,
    showRemaining: Boolean, accent: Color, modifier: Modifier = Modifier, useMetricUnits: Boolean = true) {
    if (!navigating) return
    val eta = telemetry.etaTimeLabel.takeIf { showEta && it.isNotBlank() && it != "--:--" }
    val remaining = telemetry.remainingDistanceKm.takeIf { showRemaining && it.isFinite() && it > 0f }?.let {
        if (useMetricUnits) formatNavigationDistance(it) else String.format(Locale.getDefault(), "%.1f mi", it * 0.621371f)
    }
    if (eta == null && remaining == null && (!showRemaining || telemetry.remainingMinutes <= 0)) return
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        if (eta != null) Text("ETA $eta", color = accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (remaining != null) Text("$remaining LEFT", color = accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (telemetry.remainingMinutes > 0 && showRemaining) {
            val minutes = telemetry.remainingMinutes
            Text(if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "$minutes min",
                color = accent, fontSize = 12.sp,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun RouteRibbon(route: List<Pair<Double, Double>>, position: Pair<Double, Double>?,
    telemetry: VehicleTelemetry, navigating: Boolean, accent: Color, modifier: Modifier = Modifier) {
    val prepared = remember(route) { RouteRibbonGeometry.prepare(route) }
    val live = navigating && telemetry.hasTrustedMapPosition
    val travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing && live }
    val facing = LocalMapFacing.current ?: rememberMapFacing(travelBearing, position, enabled = navigating)
    val bearing = facing.degrees
    val horizon = com.example.core.cockpit.NavigationFramingPolicy.ribbonHorizon(
        telemetry.speedKmh.takeIf { telemetry.reliableSpeed && live },
        com.example.core.cockpit.NavigationFramingPolicy.distanceMeters(telemetry.nextTurnDistanceLabel))
    val ribbon = remember(prepared, position, telemetry.journeyProgress, live, telemetry.gpsAccuracyMeters, bearing, horizon) {
        RouteRibbonGeometry.excerpt(prepared, position, telemetry.journeyProgress, live, telemetry.gpsAccuracyMeters, bearing, horizon)
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (ribbon == null) {
            Text(if (!navigating) "NO ROUTE" else if (!live) "GPS UNAVAILABLE" else "Waiting for route position",
                color = accent.copy(alpha = 0.7f), fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
        } else {
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                val xs = ribbon.points.map { it.x } + 0.0
                val ys = ribbon.points.map { it.y } + 0.0
                val minX = xs.minOrNull() ?: 0.0; val maxX = xs.maxOrNull() ?: 0.0
                val minY = ys.minOrNull() ?: 0.0; val maxY = ys.maxOrNull() ?: 0.0
                val scale = minOf(size.width * 0.90 / (maxX - minX).coerceAtLeast(30.0),
                    size.height * 0.90 / (maxY - minY).coerceAtLeast(30.0))
                fun screen(p: RouteRibbonGeometry.Point) = Offset(
                    (size.width / 2 + (p.x - (minX + maxX) / 2) * scale).toFloat(),
                    (size.height / 2 - (p.y - (minY + maxY) / 2) * scale).toFloat())
                val path = Path()
                ribbon.points.forEachIndexed { i, p -> val q = screen(p); if (i == 0) path.moveTo(q.x,q.y) else path.lineTo(q.x,q.y) }
                drawPath(path, accent.copy(alpha = 0.12f), style = Stroke(15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, accent, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val center = screen(RouteRibbonGeometry.Point(0.0, 0.0))
                if (travelBearing != null) {
                    val r = 13.dp.toPx()
                    val arrow = Path().apply {
                        moveTo(center.x, center.y - r); lineTo(center.x - r * 0.7f, center.y + r)
                        lineTo(center.x, center.y + r * 0.4f); lineTo(center.x + r * 0.7f, center.y + r); close()
                    }
                    drawPath(arrow, accent)
                } else {
                    drawCircle(accent.copy(alpha = 0.24f), 10.dp.toPx(), center)
                    drawCircle(Color.Black, 6.dp.toPx(), center)
                    drawCircle(accent, 4.dp.toPx(), center)
                }
            }
            if (ribbon.headingUp) Text(facing.label, color = accent.copy(alpha = 0.72f), fontSize = 10.sp, maxLines = 1)
            Text("© OpenStreetMap contributors", color = accent.copy(alpha = 0.65f), fontSize = 8.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

// Minute-frequency contextual strip; missing data is omitted instead of fabricated.
@Composable
internal fun ProjectionContextStrip(accent: Color, telemetry: VehicleTelemetry,
    location: Pair<Double, Double>?, source: String, showCompass: Boolean,
    metric: Boolean, showCoordinates: Boolean) {
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000L - value % 60_000L)
        }
    }
    val live = telemetry.isLiveGpsActive && !telemetry.isLocationFallback
    val facing = currentMapFacing()
    val temperature = telemetry.weatherTempC?.takeIf {
        telemetry.isLiveWeather && now - telemetry.weatherObservedAtMs in 0L..1_800_000L
    }?.let { if (metric) "$it°C weather" else "${(it * 1.8f + 32f).roundToInt()}°F weather" }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 520.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(SimpleDateFormat(if (wide) "HH:mm · dd MMM" else "HH:mm", Locale.getDefault()).format(Date(now)),
                color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(source, color = accent.copy(alpha = 0.92f), fontSize = 13.sp,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (wide && temperature != null) Text(temperature, color = accent, fontSize = 14.sp, maxLines = 1)
            if (wide && live && showCoordinates) location?.takeIf {
                it.first.isFinite() && it.second.isFinite() && it.first in -90.0..90.0 && it.second in -180.0..180.0
            }?.let { Text(String.format(Locale.US, "%.3f, %.3f", it.first, it.second),
                color = accent.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 1) }
            if (showCompass && facing.degrees != null) Text(
                com.example.core.cockpit.MapFacingPolicy.display(facing),
                color = accent, fontSize = 12.sp, maxLines = 1)
        }
    }
}
