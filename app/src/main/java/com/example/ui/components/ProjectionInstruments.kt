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
import com.example.data.model.VehicleTelemetry
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

@Composable
internal fun ProjectionSpeed(speed: Int, unit: String, accent: Color, warning: String,
    scale: Float, arcMaximum: Int?, glow: Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.testTag("hud_speedometer"), contentAlignment = Alignment.Center) {
        val digits = if (speed >= 0) speed.toString() else "—"
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val fit = minOf(maxWidth.value * 0.96f / (3f * 0.60f),
            maxHeight.value * (if (warning.isBlank()) 0.73f else 0.56f), 180f)
        val textSize = minOf(fit, fit * 0.95f * scale.coerceIn(0.85f, 1.2f)) / fontScale
        val numberSize = textSize.coerceAtLeast(12f).sp
        val arcDiameter = minOf(maxWidth, maxHeight)
        if (arcMaximum != null && arcDiameter >= 64.dp) Canvas(Modifier.size(arcDiameter)) {
            val stroke = (arcDiameter.value * 0.028f).coerceIn(4f, 9f).dp.toPx()
            val inset = stroke * 1.7f
            val diameter = size.width - 2 * inset
            if (diameter <= 0f) return@Canvas
            drawArc(accent.copy(alpha = 0.52f), 145f, 250f, false, Offset(inset, inset),
                Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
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
            Text(unit, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            if (warning.isNotBlank()) Text(warning, color = accent, fontSize = 10.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun ProjectionGuidance(telemetry: VehicleTelemetry, navigating: Boolean, accent: Color,
    large: Boolean, context: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.testTag("hud_live_map_panel"), contentAlignment = Alignment.Center) {
        val availableHeight = maxHeight
        val availableWidth = maxWidth
        val compact = availableHeight < 116.dp || availableWidth < 110.dp
        val arrowSize = minOf(maxWidth * 0.79f, maxHeight * 0.48f, if (large) 126.dp else 106.dp)
        val distance = telemetry.nextTurnDistanceLabel.takeUnless { it.isBlank() || it == "--" }
        val instruction = telemetry.nextTurnInstruction.ifBlank { telemetry.nextTurnRoad }
        val live = telemetry.isLiveGpsActive && !telemetry.isLocationFallback
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
            if (navigating) {
                Icon(maneuverIcon(instruction, true), "Next maneuver", tint = accent,
                    modifier = Modifier.size(arrowSize.coerceAtLeast(16.dp)))
                val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val label = distance ?: "GUIDANCE"
                val font = minOf(if (large) 56f else 48f, availableHeight.value * 0.28f,
                    availableWidth.value / (label.length.coerceAtLeast(3) * 0.58f)) / fontScale
                Text(label, color = accent, fontFamily = SpaceGroteskFontFamily, fontWeight = FontWeight.SemiBold,
                    fontSize = font.coerceAtLeast(12f).sp, lineHeight = font.coerceAtLeast(12f).sp,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Text(instruction, color = accent.copy(alpha = 0.90f), fontSize = if (compact) 10.sp else 14.sp,
                    maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (!live && !compact) Text("GPS UNAVAILABLE", color = accent, fontSize = 10.sp, maxLines = 1)
                if (context && live && !compact && availableHeight >= 220.dp)
                    LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
            } else Text(if (live) "NO ACTIVE ROUTE" else "WAITING FOR GPS", color = accent,
                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
        }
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
    Text(clock, color = accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
}

@Composable
internal fun ProjectionJourney(telemetry: VehicleTelemetry, navigating: Boolean, showEta: Boolean,
    showRemaining: Boolean, accent: Color, modifier: Modifier = Modifier) {
    if (!navigating) return
    val summary = listOfNotNull(
        telemetry.etaTimeLabel.takeIf { showEta && it.isNotBlank() && it != "--:--" }?.let { "ETA $it" },
        telemetry.remainingDistanceKm.takeIf { showRemaining && it.isFinite() && it > 0f }?.let { "${formatNavigationDistance(it)} REMAINING" }
    ).joinToString("  ·  ")
    if (summary.isNotBlank()) Text(summary, color = accent, style = MaterialTheme.typography.labelMedium,
        modifier = modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun RouteRibbon(route: List<Pair<Double, Double>>, position: Pair<Double, Double>?,
    telemetry: VehicleTelemetry, navigating: Boolean, accent: Color, modifier: Modifier = Modifier) {
    val prepared = remember(route) { RouteRibbonGeometry.prepare(route) }
    val live = navigating && telemetry.isLiveGpsActive && !telemetry.isLocationFallback
    val travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing && live }
    val facing = rememberMapFacing(travelBearing, position, enabled = navigating)
    val bearing = facing.degrees
    val ribbon = remember(prepared, position, telemetry.journeyProgress, live, telemetry.gpsAccuracyMeters, bearing) {
        RouteRibbonGeometry.excerpt(prepared, position, telemetry.journeyProgress, live, telemetry.gpsAccuracyMeters, bearing)
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (ribbon == null) {
            Text(if (!navigating) "NO ROUTE" else if (!live) "GPS UNAVAILABLE" else "ROUTE GEOMETRY UNAVAILABLE",
                color = accent.copy(alpha = 0.7f), fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
        } else {
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                val xs = ribbon.points.map { it.x } + 0.0
                val ys = ribbon.points.map { it.y } + 0.0
                val minX = xs.minOrNull() ?: 0.0; val maxX = xs.maxOrNull() ?: 0.0
                val minY = ys.minOrNull() ?: 0.0; val maxY = ys.maxOrNull() ?: 0.0
                val scale = minOf(size.width * 0.87 / (maxX - minX).coerceAtLeast(30.0),
                    size.height * 0.86 / (maxY - minY).coerceAtLeast(30.0))
                fun screen(p: RouteRibbonGeometry.Point) = Offset(
                    (size.width / 2 + (p.x - (minX + maxX) / 2) * scale).toFloat(),
                    (size.height / 2 - (p.y - (minY + maxY) / 2) * scale).toFloat())
                val path = Path()
                ribbon.points.forEachIndexed { i, p -> val q = screen(p); if (i == 0) path.moveTo(q.x,q.y) else path.lineTo(q.x,q.y) }
                drawPath(path, accent.copy(alpha = 0.12f), style = Stroke(15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, accent, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val center = screen(RouteRibbonGeometry.Point(0.0, 0.0))
                if (travelBearing != null) {
                    val r = 11.dp.toPx()
                    val arrow = Path().apply {
                        moveTo(center.x, center.y - r); lineTo(center.x - r * 0.7f, center.y + r)
                        lineTo(center.x, center.y + r * 0.4f); lineTo(center.x + r * 0.7f, center.y + r); close()
                    }
                    drawPath(arrow, accent)
                } else drawCircle(accent, 5.dp.toPx(), center)
            }
            Text(if (ribbon.headingUp) facing.label else "HEADING UNAVAILABLE", color = accent, fontSize = 10.sp, maxLines = 1)
            Text("© OpenStreetMap contributors", color = accent.copy(alpha = 0.65f), fontSize = 8.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}
