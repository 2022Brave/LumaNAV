package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            while (true) {
                delay(20_000L)
                shiftStep = (shiftStep + 1) % 4
            }
        } else {
            shiftStep = 0
        }
    }

    val (shiftX, shiftY) = when (shiftStep) {
        1 -> 6 to 4
        2 -> -6 to 4
        3 -> -6 to -4
        else -> 6 to -4
    }

    val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val speedVal = if (useMetricUnits) telemetry.speedKmh else (telemetry.speedKmh * 0.621371f).toInt()
    val unit = if (useMetricUnits) "km/h" else "mph"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { controlsVisible = true } }
            .systemBarsPadding()
            .padding(if (aodStyle == AodStyle.MAP) 0.dp else 24.dp)
    ) {
        if (aodStyle == AodStyle.MAP) {
            NativeMapLibreView(
                currentLocation = currentLocation,
                routePoints = routePoints,
                headingDegrees = headingDegrees,
                accent = ElectricCyan,
                modifier = Modifier.fillMaxSize(),
                attributionBottomMarginDp = 88,
                wireframeMode = true,
                show3DBuildings = false
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(shiftX, shiftY) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "LumaNAV · ${aodStyle.label}",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.5.sp),
                color = ElectricCyan.copy(alpha = 0.72f)
            )

            Text(
                text = if (telemetry.isLiveGpsActive) "$speedVal $unit" else "— $unit",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (aodStyle == AodStyle.MAP) 40.sp else 34.sp,
                color = ElectricCyan.copy(alpha = 0.92f)
            )
            if (hasActiveMedia && !nowPlayingTitle.isNullOrBlank()) {
                Text(
                    text = "♪ $nowPlayingTitle · ${nowPlayingArtist.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GlassWhite.copy(alpha = 0.48f),
                    maxLines = 1
                )
            }

            when (aodStyle) {
                AodStyle.MAP -> {
                    Text(
                        text = if (isNavigating) telemetry.destinationLabel.takeIf { it.isNotBlank() }?.let { "TO · $it" } ?: "ACTIVE NAVIGATION" else "NO ACTIVE ROUTE",
                        style = MaterialTheme.typography.titleLarge,
                        color = GlassWhite,
                        modifier = Modifier.padding(top = 56.dp)
                    )
                    Surface(
                        color = Color(0xB8000810),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.26f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = maneuverIcon(telemetry.nextTurnInstruction, isNavigating),
                                contentDescription = "Next turn",
                                tint = ElectricCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (isNavigating) listOfNotNull(telemetry.nextTurnDistanceLabel.takeIf { it.isNotBlank() && it != "--" }, telemetry.nextTurnInstruction).joinToString(" · ") else "No active route",
                                style = MaterialTheme.typography.titleMedium,
                                color = GlassWhite.copy(alpha = 0.92f),
                                maxLines = 2
                            )
                        }
                    }
                }

            }

            Text(
                text = "AMOLED Low-Power Pixel-Shift Active",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        // Controls fade away after four seconds to keep the AOD canvas quiet.
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(if (reducedMotion) 120 else 220)),
            exit = fadeOut(tween(if (reducedMotion) 120 else 320)),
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
