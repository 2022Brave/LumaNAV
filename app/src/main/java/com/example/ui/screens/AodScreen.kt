package com.example.ui.screens

import com.example.ui.components.rememberMovableSlot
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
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
import com.example.ui.components.ProjectionSpeed
import com.example.ui.components.ProjectionGuidance
import com.example.ui.components.ProjectionJourney
import com.example.ui.components.ProjectionClock
import com.example.core.cockpit.HudProjectionPolicy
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
    modifier: Modifier = Modifier,
    overspeedThresholdKmh: Int = 0,
    externalGuidance: Boolean = false,
    navigationSourceLabel: String? = null,
    routeProgressFraction: Double = telemetry.journeyProgress.toDouble()
) {
    val isLandscapeWide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    var shiftStep by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(true) }
    var touchEpoch by remember { mutableIntStateOf(0) }

    LaunchedEffect(controlsVisible, aodStyle, touchEpoch) {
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

    val live = telemetry.hasTrustedMapPosition
    val speedVal = if (!telemetry.isLiveGpsActive || telemetry.isLocationFallback || !telemetry.reliableSpeed) -1 else if (useMetricUnits) telemetry.speedKmh else (telemetry.speedKmh * 0.621371f).toInt()
    val unit = if (useMetricUnits) "KM/H" else "MPH"
    val accent = ElectricCyan.copy(alpha = 0.88f)
    val warning = HudProjectionPolicy.isOverspeed(telemetry, overspeedThresholdKmh)
    val warningLabel = if (warning) "SET ALERT · ${if (useMetricUnits) overspeedThresholdKmh else (overspeedThresholdKmh * 0.621371f).toInt()} $unit" else ""

    Column(modifier.fillMaxSize().background(Color.Black)
        .pointerInput(Unit) { detectTapGestures { controlsVisible = true; touchEpoch++ } }
        .padding(horizontal = 3.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth > maxHeight
            val compact = maxHeight < 230.dp || maxWidth < 320.dp
            val speed = rememberMovableSlot<Modifier> { slot ->
                ProjectionSpeed(speedVal, unit, if (warning) Color(0xFFFF2A4B) else accent,
                    warningLabel, 1f, null, 0f, slot.offset { IntOffset(shiftX, shiftY) }, status = telemetry.speedQualityLabel)
            }
            val guidance = rememberMovableSlot<Modifier> { slot ->
                ProjectionGuidance(telemetry, isNavigating, accent, true, !compact,
                    slot.offset { IntOffset(-shiftX, -shiftY) }, externalGuidance, navigationSourceLabel)
            }
            val map = rememberMovableSlot<Modifier> { slot ->
                Box(slot) {
                    if (aodStyle == AodStyle.MAP) NativeMapLibreView(
                        currentLocation = currentLocation,
                        routePoints = routePoints.takeIf { isNavigating && !externalGuidance }.orEmpty(),
                        routeProgressFraction = routeProgressFraction,
                        allowRouteSnap = com.example.data.maps.RoutePositionStatus.allowsMarkerSnap(telemetry.nextTurnInstruction),
                        headingDegrees = headingDegrees,
                        accent = accent,
                        travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing && live },
                        retainedTravelBearing = telemetry.lastTravelBearingDegrees,
                        livePosition = live,
                        navigating = isNavigating,
                        trustedSpeedKmh = telemetry.speedKmh.takeIf { telemetry.reliableSpeed && live },
                        nextTurnDistance = telemetry.nextTurnDistanceLabel,
                        modifier = Modifier.fillMaxSize(),
                        attributionBottomMarginDp = 8,
                        wireframeMode = true,
                        show3DBuildings = false,
                        ambientMode = true
                    )
                    if (!live && currentLocation != null) Text(telemetry.gpsQualityLabel, color = accent,
                        fontSize = 10.sp, maxLines = 1, modifier = Modifier.align(Alignment.TopStart)
                            .background(Color.Black).padding(4.dp))
                    if (externalGuidance) Text("POSITION MAP · ROUTE NOT SHARED", color = accent,
                        fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.TopCenter).background(Color.Black).padding(4.dp))
                }
            }
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!compact) com.example.ui.components.ProjectionContextStrip(
                    accent = accent, telemetry = telemetry, location = currentLocation,
                    source = navigationSourceLabel?.takeIf { isNavigating && it.isNotBlank() } ?: "LumaNAV",
                    showCompass = true, metric = useMetricUnits, showCoordinates = false
                )
                if (wide) Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    speed(Modifier.weight(0.90f).fillMaxHeight())
                    map(Modifier.weight(2.4f).fillMaxHeight())
                    if (isNavigating) guidance(Modifier.weight(1.2f).fillMaxHeight())
                } else Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    speed(Modifier.weight(0.90f).fillMaxWidth())
                    map(Modifier.weight(2.65f).fillMaxWidth())
                    if (isNavigating) guidance(Modifier.weight(1.10f).fillMaxWidth())
                }
                ProjectionJourney(telemetry, isNavigating, true, true, accent,
                    Modifier.offset { IntOffset(shiftX, shiftY) }, useMetricUnits)
            }
        }

        // Controls fade away after four seconds to keep the AOD canvas quiet.
        Box(Modifier.fillMaxWidth().then(if (controlsVisible) Modifier.height(52.dp) else Modifier)) {
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(if (reducedMotion) 0 else 220)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 320)),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Bottom Style Switcher & Wake Control
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
    
                Surface(
                    color = Color(0xFF10171B),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.7.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .testTag("aod_wake_button")
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onExitAod)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PowerSettingsNew,
                            contentDescription = "Wake LumaNAV Drive",
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Wake", style = MaterialTheme.typography.labelMedium, color = GlassWhite, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
}
