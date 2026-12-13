package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PowerSettingsNew
import com.example.ui.components.maneuverIcon
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AodStyle
import com.example.data.model.VehicleTelemetry
import com.example.ui.components.formatNavigationDistance
import com.example.ui.components.LiquidGlassLens
import com.example.ui.components.NativeMapLibreView
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.IceBlue
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure AMOLED #000000 Always-On Navigation Display.
 * Uses a low-frequency 20-second discrete pixel-shift for burn-in protection without 60fps GPU wakeups.
 */
@Composable
fun AodScreen(
    aodStyle: AodStyle,
    telemetry: VehicleTelemetry,
    useMetricUnits: Boolean,
    currentLocation: Pair<Double, Double>?,
    routePoints: List<Pair<Double, Double>>,
    headingDegrees: Int,
    isNavigating: Boolean,
    nowPlayingTitle: String? = null,
    nowPlayingArtist: String? = null,
    hasActiveMedia: Boolean = false,
    onSelectAodStyle: (AodStyle) -> Unit,
    onExitAod: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLandscapeWide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    var shiftStep by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(controlsVisible, aodStyle) {
        if (controlsVisible) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    // Discrete burn-in mitigation is not a continuous animation. Keep it active
    // even when AOD's performance policy requests reduced motion.
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            shiftStep = (shiftStep + 1) % 4
        }
    }

    val (shiftX, shiftY) = when (shiftStep) {
        1 -> 6 to 4
        2 -> -6 to 4
        3 -> -6 to -4
        else -> 6 to -4
    }

    val speedVal = if (useMetricUnits) telemetry.speedKmh else (telemetry.speedKmh * 0.621371f).toInt()
    val unit = if (useMetricUnits) "km/h" else "mph"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { controlsVisible = true } }
            .systemBarsPadding()
            .padding(if (aodStyle == AodStyle.MAP) 0.dp else 24.dp)
    ) {
        if (aodStyle == AodStyle.MAP) {
            NativeMapLibreView(
                currentLocation = currentLocation.takeIf { telemetry.isLiveGpsActive && !telemetry.isLocationFallback },
                routePoints = routePoints,
                headingDegrees = headingDegrees,
                accent = ElectricCyan,
                travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing },
                livePosition = telemetry.isLiveGpsActive && !telemetry.isLocationFallback,
                modifier = Modifier.fillMaxSize(),
                attributionBottomMarginDp = 88,
                wireframeMode = true,
                show3DBuildings = false,
                ambientMode = true
            )
        }
        val compact = maxHeight < 360.dp || maxWidth < 340.dp
        val guidanceWidth = minOf(maxWidth - 28.dp, 520.dp).coerceAtLeast(0.dp)
        val speedFontSize = minOf(if (compact) 54f else 76f, maxHeight.value * 0.23f, maxWidth.value * 0.25f)
            .coerceAtLeast(24f).sp
        val arrowSize = if (compact) 40.dp else 48.dp
        Column(
            modifier = Modifier.align(Alignment.Center)
                .offset { IntOffset(shiftX, shiftY) }
                .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp)
        ) {
            Surface(color = Color.Black.copy(alpha = 0.90f), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = if (compact) 4.dp else 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (telemetry.isLiveGpsActive && !telemetry.isLocationFallback && telemetry.reliableSpeed) "$speedVal" else "—",
                        fontFamily = SpaceGroteskFontFamily, fontWeight = FontWeight.SemiBold,
                        fontSize = speedFontSize, color = ElectricCyan, maxLines = 1)
                    Text(unit, color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (isNavigating) {
                Surface(color = Color(0xE6000810), shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(0.8.dp, ElectricCyan.copy(alpha = 0.32f)),
                    modifier = Modifier.width(guidanceWidth)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(maneuverIcon(telemetry.nextTurnInstruction, true), "Next turn",
                            tint = ElectricCyan, modifier = Modifier.size(arrowSize))
                        Column(Modifier.weight(1f)) {
                            telemetry.nextTurnDistanceLabel.takeUnless { it.isBlank() || it == "--" }?.let {
                                Text(it, color = ElectricCyan, style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, maxLines = 1)
                            }
                            Text(telemetry.nextTurnInstruction.ifBlank { telemetry.nextTurnRoad },
                                color = GlassWhite, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (!compact && telemetry.destinationLabel.isNotBlank()) Text(telemetry.destinationLabel,
                                color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                Text("NO ACTIVE ROUTE", color = GlassWhite, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(10.dp)).padding(6.dp))
            }
            if (!compact && hasActiveMedia && !nowPlayingTitle.isNullOrBlank()) {
                Text("♪ $nowPlayingTitle", style = MaterialTheme.typography.labelMedium,
                    color = GlassWhite.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }

        // Controls fade away after four seconds to keep the AOD canvas quiet.
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(if (reducedMotion) 0 else 220)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 320)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            // Bottom Style Switcher & Wake Control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
    
                Surface(
                    color = DeepBlue.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan),
                    modifier = Modifier
                        .testTag("aod_wake_button")
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onExitAod)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PowerSettingsNew,
                            contentDescription = "Wake LumaNAV Drive",
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("WAKE / EXIT", style = MaterialTheme.typography.labelLarge, color = GlassWhite, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
