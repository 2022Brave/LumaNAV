package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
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
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val overspeedActive = overspeedThresholdKmh > 0 && telemetry.speedKmh > overspeedThresholdKmh
    val pulseTransition = rememberInfiniteTransition(label = "overspeedRingPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "overspeedRingAlpha"
    )
    val ringAccent = if (overspeedActive) Color(0xFFFF2A4B).copy(alpha = pulseAlpha) else null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth(), pageSpacing = 8.dp) { page ->
            when (page) {
                0 -> ActiveSpeedometerCard(
                    speedValue = telemetry.speedKmh, maxSpeed = 160, unitLabel = "km/h",
                    speedLimitValue = telemetry.speedLimitKmh, headingCardinal = telemetry.headingCardinal,
                    isLiveGps = telemetry.isLiveGpsActive, onClick = onOpenHud, modifier = Modifier.fillMaxSize(), accentOverride = ringAccent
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
                    MetricGridRow("HEADING", "${telemetry.headingCardinal} · %03d°".format(telemetry.headingDegrees),
                        "ACCURACY", telemetry.gpsAccuracyMeters?.let { "± %.0f m".format(it) } ?: "ACQUIRING")
                    MetricGridRow("ALTITUDE", telemetry.altitudeMeters?.let { "%.0f m".format(it) } ?: "UNAVAILABLE",
                        "GPS STATUS", if (telemetry.isLiveGpsActive) "LIVE FIX" else "SEARCHING")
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
private fun TelemetryPanel(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxSize(),
        color = Color.Black.copy(alpha = 0.36f),
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassWhite.copy(alpha = 0.22f))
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
        modifier.fillMaxSize().background(Color.White.copy(alpha = 0.035f), RoundedCornerShape(10.dp))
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
