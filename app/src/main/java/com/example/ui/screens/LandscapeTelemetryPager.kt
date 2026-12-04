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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LandscapeTelemetryPager(telemetry: VehicleTelemetry, currentLocation: Pair<Double, Double>?, onOpenHud: () -> Unit, modifier: Modifier = Modifier) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    var distanceKm by remember { mutableFloatStateOf(0f) }
    var durationSeconds by remember { mutableIntStateOf(0) }
    var topSpeed by remember { mutableIntStateOf(0) }
    var previousFix by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    LaunchedEffect(telemetry.speedKmh, telemetry.isLiveGpsActive) {
        if (telemetry.isLiveGpsActive) topSpeed = maxOf(topSpeed, telemetry.speedKmh)
    }
    LaunchedEffect(currentLocation, telemetry.isLiveGpsActive) {
        val previous = previousFix
        if (currentLocation != null && telemetry.isLiveGpsActive && previous != null) {
            val delta = distanceBetweenKm(previous, currentLocation)
            if (delta in 0.001..0.15) distanceKm += delta.toFloat()
        }
        if (currentLocation != null && telemetry.isLiveGpsActive) previousFix = currentLocation
    }
    LaunchedEffect(telemetry.isLiveGpsActive, telemetry.speedKmh) {
        if (telemetry.isLiveGpsActive && telemetry.speedKmh > 0) {
            delay(1000)
            durationSeconds++
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth(), pageSpacing = 8.dp) { page ->
            when (page) {
                0 -> ActiveSpeedometerCard(
                    speedValue = telemetry.speedKmh, maxSpeed = 160, unitLabel = "km/h",
                    speedLimitValue = telemetry.speedLimitKmh, headingCardinal = telemetry.headingCardinal,
                    isLiveGps = telemetry.isLiveGpsActive, onClick = onOpenHud, modifier = Modifier.fillMaxSize()
                )
                1 -> TelemetryPanel("TRIP COMPUTER", "LIVE SESSION") {
                    MetricRow("DISTANCE", "%.2f km".format(distanceKm))
                    MetricRow("DURATION", formatTripDuration(durationSeconds))
                    MetricRow("AVG SPEED", "%.1f km/h".format(if (durationSeconds > 0) distanceKm * 3600f / durationSeconds else 0f))
                    MetricRow("TOP SPEED", "$topSpeed km/h")
                }
                else -> TelemetryPanel("COMPASS & GPS", "POSITION STATUS") {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("%03d°".format(telemetry.headingDegrees), color = ElectricCyan, fontSize = 42.sp, fontWeight = FontWeight.Light)
                    }
                    MetricRow("HEADING", telemetry.headingCardinal)
                    MetricRow("GPS ACCURACY", telemetry.gpsAccuracyMeters?.let { "± %.0f m".format(it) } ?: "ACQUIRING")
                    MetricRow("GPS FIX", if (telemetry.isLiveGpsActive) "LIVE" else "SEARCHING")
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
    Surface(Modifier.fillMaxSize(), color = Color(0xEE080E16), shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.20f))) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = GlassWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            content()
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        Text(value, color = GlassWhite, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun formatTripDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun distanceBetweenKm(a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
    val r = 6371.0
    val lat1 = Math.toRadians(a.first)
    val lat2 = Math.toRadians(b.first)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(b.second - a.second)
    val h = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(h), sqrt(1 - h))
}
