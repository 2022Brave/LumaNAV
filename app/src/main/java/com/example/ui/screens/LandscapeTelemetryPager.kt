package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.components.LumaMotion
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.example.ui.components.fitSpeedNumerals
import com.example.ui.theme.SpaceGroteskFontFamily
import androidx.compose.ui.unit.sp
import com.example.data.model.VehicleTelemetry
import com.example.ui.components.ActiveSpeedometerCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LandscapeTelemetryPager(
    telemetry: VehicleTelemetry,
    currentLocation: Pair<Double, Double>?,
    onOpenHud: () -> Unit,
    overspeedThresholdKmh: Int = 0,
    modifier: Modifier = Modifier,
    speedDisplay: Int = telemetry.speedKmh,
    speedUnit: String = "km/h",
    maxSpeed: Int = 160,
    analog: Boolean = true
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val facing = com.example.ui.components.currentMapFacing(telemetry.headingDegrees.takeIf {
        telemetry.hasLiveTravelBearing && telemetry.isLiveGpsActive && !telemetry.isLocationFallback })
    val headingDisplay = com.example.core.cockpit.MapFacingPolicy.display(facing)
    val overspeedActive = telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed && overspeedThresholdKmh > 0 && telemetry.speedKmh > overspeedThresholdKmh
    val ringAccent = if (overspeedActive) Color(0xFFFF2A4B) else com.example.ui.theme.ElectricCyan
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth(), pageSpacing = 8.dp) { page ->
            when (page) {
                0 -> PrecisionSpeedInstrument(
                    speed = speedDisplay, maxSpeed = maxSpeed, unit = speedUnit,
                    live = telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed, heading = if (facing.degrees != null && telemetry.hasTrustedMapPosition) headingDisplay else telemetry.speedQualityLabel,
                    status = telemetry.speedQualityLabel,
                    accent = ringAccent, onOpenHud = onOpenHud, analog = analog, modifier = Modifier.fillMaxSize()
                )
                1 -> TelemetryPanel("TRIP COMPUTER", if (telemetry.isTripActive) "RECORDING · AUTO TRIP" else "WAITING FOR 15 KM/H") {
                    MetricGrid {
                    MetricGridRow("DISTANCE", "%.2f km".format(telemetry.tripDistanceKm),
                        "DURATION", formatTripDuration(telemetry.tripDurationSeconds))
                    MetricGridRow("AVG SPEED", "%.1f km/h".format(telemetry.tripAverageSpeedKmh),
                        "TOP SPEED", "${telemetry.tripTopSpeedKmh} km/h")
                }
                }
                else -> TelemetryPanel("COMPASS & GPS", "LIVE POSITION STATUS") {
                    MetricGrid {
                    MetricGridRow(facing.label, headingDisplay,
                        "ACCURACY", telemetry.gpsAccuracyMeters?.let { "± %.0f m".format(it) } ?: "ACQUIRING")
                    MetricGridRow("ALTITUDE", telemetry.altitudeMeters?.let { "%.0f m".format(it) } ?: "UNAVAILABLE",
                        "GPS STATUS", telemetry.gpsQualityLabel)
                }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { index ->
                Box(Modifier.padding(horizontal = 3.dp).size(if (pagerState.currentPage == index) 16.dp else 5.dp, 5.dp)
                    .background(if (pagerState.currentPage == index) ElectricCyan else Color(0xFF53616D), CircleShape))
            }
            Text(when (pagerState.currentPage) { 0 -> "SPEED"; 1 -> "TRIP"; else -> "COMPASS" },
                color = TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
internal fun PrecisionSpeedInstrument(
    speed: Int, maxSpeed: Int, unit: String, live: Boolean, heading: String,
    accent: Color, onOpenHud: () -> Unit, modifier: Modifier = Modifier, analog: Boolean = true,
    status: String = "GPS pending"
) {
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val fraction by animateFloatAsState(
        targetValue = if (live) (speed.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(if (reduced || !live) 0 else LumaMotion.CompactDurationMs, easing = LumaMotion.LaminarEasing),
        label = "precisionSpeedArc"
    )
    Surface(modifier.clickable(onClick = onOpenHud), color = Color.Transparent,
        shape = RoundedCornerShape(18.dp)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp), contentAlignment = Alignment.Center) {
            val diameter = minOf(maxWidth, maxHeight).coerceAtMost(280.dp)
            val digits = if (live) speed.toString() else "—"
            val fontScale = LocalDensity.current.fontScale
            val numberSize = fitSpeedNumerals(diameter.value, digits.length, fontScale, analog)
            Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                if (analog) Canvas(Modifier.fillMaxSize()) {
                    val stroke = 5.dp.toPx()
                    val radius = (size.minDimension / 2f - 12.dp.toPx()).coerceAtLeast(1f)
                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2, radius * 2)
                    drawArc(Color(0xFF344049), 135f, 270f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    if (live) drawArc(accent, 135f, 270f * fraction, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    for (i in 0..24) {
                        val a = (135.0 + i * 270.0 / 24) * Math.PI / 180.0
                        val outer = radius - 7.dp.toPx()
                        val inner = outer - (if (i % 4 == 0) 5.dp else 2.dp).toPx()
                        if (inner > 0) drawLine(Color(0xFF66737D),
                            Offset(center.x + cos(a).toFloat() * inner, center.y + sin(a).toFloat() * inner),
                            Offset(center.x + cos(a).toFloat() * outer, center.y + sin(a).toFloat() * outer),
                            strokeWidth = 1.dp.toPx())
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(digits, color = GlassWhite,
                        fontFamily = SpaceGroteskFontFamily, fontSize = numberSize.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    Text(unit.uppercase(), color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    if (diameter >= 104.dp) Text(if (live && heading != "UNAVAILABLE") heading else status, color = accent,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TelemetryPanel(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxSize(),
        color = Color.Transparent,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(title, color = GlassWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            content()
        }
    }
}

@Composable
private fun ColumnScope.MetricGrid(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}

@Composable
private fun ColumnScope.MetricGridRow(
    firstLabel: String,
    firstValue: String,
    secondLabel: String,
    secondValue: String
) {
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricGridCell(firstLabel, firstValue, Modifier.weight(1f))
        MetricGridCell(secondLabel, secondValue, Modifier.weight(1f))
    }
}

@Composable
private fun MetricGridCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(Color.White.copy(alpha = 0.025f), RoundedCornerShape(10.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        Text(value, color = GlassWhite, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

private fun formatTripDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
