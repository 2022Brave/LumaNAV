package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaAppSource
import com.example.data.model.MediaTrack
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.IceBlue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PulseClear
import com.example.ui.theme.PulseCongestion
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Active Cockpit Top-Right Speedometer Card:
 * Matches reference Active Cockpit blueprint:
 * - Left: Segmented tick horseshoe gauge (135° -> 405°), Electric Cyan sweep, bold speed & unit
 * - Right: Red-ring Speed Limit sign, Heading chevron + cardinal, GPS status dot
 */
@Composable
fun ActiveSpeedometerCard(
    speedValue: Int,
    maxSpeed: Int,
    unitLabel: String,
    speedLimitValue: Int?,
    headingCardinal: String,
    isLiveGps: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null
) {
    val accent = accentOverride ?: LocalAuvionyxPalette.current.accentPrimary

    LiquidGlassCockpitCard(
        modifier = modifier
            .testTag("active_speedometer_card")
            .clip(RoundedCornerShape(24.dp))
            .photonLuminousTouch(pressScale = 0.98f, onClick = onClick),
        cornerRadius = 24.dp,
        bottomCyanBloom = true,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Dial Arc + Numeric Readout
            BoxWithConstraints(
                modifier = Modifier
                    .weight(0.68f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val dialDiameter = minOf(maxWidth, maxHeight).coerceAtMost(192.dp)
                Box(
                    modifier = Modifier.size(dialDiameter),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 9.dp.toPx()
                        val tickRingInset = stroke + 6.dp.toPx()
                        val arcSize = Size(size.width - tickRingInset * 2, size.height - tickRingInset * 2)
                        val startAngle = 135f
                        val sweepTotal = 270f
                        val fraction = (speedValue.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension / 2f - 3.dp.toPx()
                        val innerTickR = outerR - 9.dp.toPx()

                        // Background dark track
                        drawArc(
                            color = GlassWhite.copy(alpha = 0.09f),
                            startAngle = startAngle,
                            sweepAngle = sweepTotal,
                            useCenter = false,
                            topLeft = Offset(tickRingInset, tickRingInset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )

                        // Radial peripheral ticks matching Active Cockpit gauge
                        val totalTicks = 28
                        val activeTickCutoff = (fraction * totalTicks).toInt()
                        for (i in 0..totalTicks) {
                            val angleDeg = startAngle + (sweepTotal * i / totalTicks)
                            val rad = angleDeg * (PI / 180.0)
                            val cosA = cos(rad).toFloat()
                            val sinA = sin(rad).toFloat()
                            val isLit = i <= activeTickCutoff && speedValue > 0
                            drawLine(
                                color = if (isLit) accent.copy(alpha = 0.85f) else GlassWhite.copy(alpha = 0.22f),
                                start = Offset(cx + cosA * innerTickR, cy + sinA * innerTickR),
                                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                                strokeWidth = if (i % 4 == 0) 1.8.dp.toPx() else 1.1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Swept cyan/ice illuminated arc
                        if (fraction > 0f) {
                            drawArc(
                                color = accent.copy(alpha = 0.24f),
                                startAngle = startAngle,
                                sweepAngle = sweepTotal * fraction,
                                useCenter = false,
                                topLeft = Offset(tickRingInset, tickRingInset),
                                size = arcSize,
                                style = Stroke(width = stroke + 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(DeepBlue, accent, IceBlue, GlassWhite)
                                ),
                                startAngle = startAngle,
                                sweepAngle = sweepTotal * fraction,
                                useCenter = false,
                                topLeft = Offset(tickRingInset, tickRingInset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )

                            val tipRad = (startAngle + sweepTotal * fraction) * (PI / 180.0)
                            val arcRadius = arcSize.width / 2f
                            val tipCenter = Offset(
                                cx + cos(tipRad).toFloat() * arcRadius,
                                cy + sin(tipRad).toFloat() * arcRadius
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(GlassWhite, accent.copy(alpha = 0.5f), Color.Transparent),
                                    center = tipCenter,
                                    radius = 12.dp.toPx()
                                ),
                                radius = 12.dp.toPx(),
                                center = tipCenter
                            )
                            drawCircle(color = GlassWhite, radius = 3.2.dp.toPx(), center = tipCenter)
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text(
                            text = "$speedValue",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (dialDiameter < 150.dp) 38.sp else 48.sp,
                            lineHeight = 50.sp,
                            color = GlassWhite
                        )
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Right Column: Speed Limit Circle + Heading + GPS Status
            Column(
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                // Conventional Speed Limit Sign
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (speedLimitValue != null) GlassWhite else Color(0xFF0A1019))
                        .border(
                            width = 4.dp,
                            color = if (speedLimitValue != null) PulseCongestion else GlassWhite.copy(alpha = 0.25f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = speedLimitValue?.toString() ?: "--",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (speedLimitValue != null) ObsidianBlack else TextMuted
                    )
                }

                // Heading Arrow + Cardinal
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Canvas(modifier = Modifier.size(10.dp)) {
                        val arrow = Path().apply {
                            moveTo(size.width * 0.5f, 0f)
                            lineTo(size.width, size.height)
                            lineTo(size.width * 0.5f, size.height * 0.72f)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(arrow, color = GlassWhite)
                    }
                    Text(
                        text = headingCardinal,
                        style = MaterialTheme.typography.labelLarge,
                        color = GlassWhite
                    )
                }

                // GPS status indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isLiveGps) PulseClear else TextMuted)
                    )
                    Text(
                        text = "GPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = GlassWhite
                    )
                }
            }
        }
    }
}

/**
 * Immersive Idle Cockpit Prominent Left Floating Speedometer Ring:
 * Matches reference Idle Cockpit blueprint (floating large glossy frosted ring on left side of map):
 * - Thick frosted translucent circular bezel with top-left bright white specular glare
 * - Glowing segmented cyan radial speed arc
 * - Large bold italic-styled speed numeral + km/h
 */
@Composable
fun IdleProminentSpeedometer(
    speedValue: Int,
    maxSpeed: Int,
    unitLabel: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalAuvionyxPalette.current.accentPrimary

    Box(
        modifier = modifier
            .testTag("idle_prominent_speedometer")
            .size(252.dp)
            .drawBehind {
                // Soft ambient outer cyan rim bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.35f, size.height * 0.25f),
                        radius = size.maxDimension * 0.72f
                    )
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val outerR = minOf(w, h) / 2f - 4.dp.toPx()

            // Frosted translucent obsidian disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x9E040A12),
                        Color(0xC202060D),
                        Color(0xD9050F1C)
                    ),
                    center = Offset(cx, cy),
                    radius = outerR
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )

            // Subtle inner dark glass bezel shadow
            drawCircle(
                color = GlassWhite.copy(alpha = 0.14f),
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Segmented cyan speed arc (matches left illuminated crescent of Idle blueprint)
            val strokeW = 14.dp.toPx()
            val arcInset = 18.dp.toPx()
            val arcSize = Size(w - arcInset * 2, h - arcInset * 2)
            val startAngle = 142f
            val sweepTotal = 256f
            val fraction = (speedValue.toFloat() / maxSpeed.coerceAtLeast(1)).coerceIn(0f, 1f)

            // Faint recessed track
            drawArc(
                color = GlassWhite.copy(alpha = 0.08f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = strokeW)
            )

            // Illuminated cyan progression arc
            if (fraction > 0f) {
                drawArc(
                    color = accent.copy(alpha = 0.24f),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * fraction,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = arcSize,
                    style = Stroke(width = strokeW + 8.dp.toPx())
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(DeepBlue, accent, GlassWhite, IceBlue)
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * fraction,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = arcSize,
                    style = Stroke(width = strokeW)
                )
            }

            // Segmented dividers cleanly cutting across the arc
            val segments = 16
            val arcR = arcSize.width / 2f
            for (i in 0..segments) {
                val deg = startAngle + (sweepTotal * i / segments)
                val rad = deg * (PI / 180.0)
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                drawLine(
                    color = Color(0xCC02060C),
                    start = Offset(cx + cosA * (arcR - strokeW * 0.65f), cy + sinA * (arcR - strokeW * 0.65f)),
                    end = Offset(cx + cosA * (arcR + strokeW * 0.65f), cy + sinA * (arcR + strokeW * 0.65f)),
                    strokeWidth = 1.6.dp.toPx()
                )
            }

            // Top-left bright white-cyan glass specular rim arc
            drawArc(
                brush = Brush.linearGradient(
                    listOf(GlassWhite.copy(alpha = 0.85f), accent.copy(alpha = 0.65f), Color.Transparent)
                ),
                startAngle = 175f,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                size = Size(w - 8.dp.toPx(), h - 8.dp.toPx()),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$speedValue",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = 72.sp,
                lineHeight = 72.sp,
                color = GlassWhite
            )
            Text(
                text = unitLabel,
                fontFamily = SpaceGroteskFontFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = TextSecondary
            )

        }
    }
}

/**
 * Reusable Liquid Glass Media Player Card:
 * - Active Cockpit mode (`compactMode = false`): Art + Title/Artist + Source Icon + Cyan Slider + 5-button row (Shuffle, Prev, Glowing Play/Pause, Next, Favorite)
 * - Idle Cockpit mode (`compactMode = true`): Floating frosted card + Art + Title/Artist + Cyan Slider + Compact 3-button row (Prev, Glowing Play/Pause, Next)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CockpitMediaPlayerCard(
    track: MediaTrack,
    source: MediaAppSource,
    isPlaying: Boolean,
    isShuffle: Boolean,
    isFavorite: Boolean,
    positionSec: Int,
    compactMode: Boolean,
    externalArtwork: Bitmap? = null,
    onOpenMusic: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSeek: (Int) -> Unit,
    isRepeat: Boolean = false,
    onToggleRepeat: () -> Unit = {},
    artworkSize: Dp = 66.dp,
    showRepeat: Boolean = false,
    mediaFirstMode: Boolean = false,
    modifier: Modifier = Modifier,
    playerLabel: String? = null
) {
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val artistLine = listOfNotNull(playerLabel, track.artist.takeIf { it.isNotBlank() }).joinToString(" · ")

    if (mediaFirstMode) {
        Box(modifier = modifier.clip(RoundedCornerShape(24.dp))) {
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(0.56f).align(Alignment.TopCenter)
            ) {
                if (externalArtwork != null) {
                    Image(
                        bitmap = externalArtwork.asImageBitmap(),
                        contentDescription = "Current track album artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AlbumArtworkArt(track.artVariant, track.adaptiveColor, 0.dp, Modifier.fillMaxSize())
                }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.02f),
                        0.42f to Color.Black.copy(alpha = 0.24f),
                        0.58f to Color.Black.copy(alpha = 0.78f),
                        1f to Color.Black.copy(alpha = 0.98f)
                    )
                )
            )
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = GlassWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth().basicMarquee()
                    )
                    Text(
                        text = artistLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth().basicMarquee()
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CockpitWavyProgressBar(positionSec, track.durationSec, isPlaying, track.adaptiveColor, onSeek)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatDuration(positionSec), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(formatDuration(track.durationSec), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevTrack,
                        modifier = Modifier.size(44.dp).clip(CircleShape).testTag("active_media_prev")
                    ) {
                        Icon(Icons.Outlined.SkipPrevious, "Previous track", tint = GlassWhite, modifier = Modifier.size(26.dp))
                    }
                    ObsidianPlayPauseButton(isPlaying, onPlayPause, "active_media_play_pause", 54.dp)
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier.size(44.dp).clip(CircleShape).testTag("active_media_next")
                    ) {
                        Icon(Icons.Outlined.SkipNext, "Next track", tint = GlassWhite, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
        return
    }

    Box(modifier = modifier) {
        if (externalArtwork != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Image(
                bitmap = externalArtwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(24.dp)
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        listOf(track.adaptiveColor.copy(alpha = 0.58f), Color(0xFF002B36), Color(0xFF000000))
                    )
                )
            )
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
    LiquidGlassCockpitCard(
        modifier = Modifier.fillMaxSize()
            .testTag(if (compactMode) "idle_media_card" else "active_media_card")
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
            .photonLuminousTouch(pressScale = 0.98f, onClick = onOpenMusic),
        cornerRadius = 24.dp,
        bottomCyanBloom = true,
        translucentFloating = compactMode,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Album Art + Track Info + Source Badge (active mode)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Crossfade(
                    targetState = externalArtwork,
                    animationSpec = tween(350),
                    label = "cockpitAlbumArtCrossfade"
                ) { artwork ->
                    if (artwork != null) {
                        Image(
                            bitmap = artwork.asImageBitmap(),
                            contentDescription = "Current track album artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(if (compactMode) 58.dp else artworkSize)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else if (isPlaying) {
                        Box(
                            modifier = Modifier.size(if (compactMode) 58.dp else artworkSize)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.radialGradient(listOf(track.adaptiveColor.copy(alpha = 0.48f), Color.Black))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = track.adaptiveColor, modifier = Modifier.size(28.dp))
                        }
                    } else {
                        AlbumArtworkArt(
                            artVariant = track.artVariant,
                            accentColor = track.adaptiveColor,
                            cornerRadius = 14.dp,
                            modifier = Modifier.size(if (compactMode) 58.dp else artworkSize)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = GlassWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth().basicMarquee()
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = artistLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth().basicMarquee()
                    )
                }
                if (!compactMode) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .border(0.8.dp, accent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (source) {
                                MediaAppSource.SPOTIFY -> Icons.Outlined.GraphicEq
                                else -> Icons.Outlined.MusicNote
                            },
                            contentDescription = playerLabel ?: "Media player",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Middle: Sleek Cyan Progress Scrubber + Timestamps
            Column(modifier = Modifier.fillMaxWidth()) {
                CockpitWavyProgressBar(positionSec, track.durationSec, isPlaying, track.adaptiveColor, onSeek)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(positionSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = formatDuration(track.durationSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // Bottom Row: Transport Buttons
            if (compactMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevTrack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .photonLuminousTouch(pressScale = 0.90f)
                            .testTag("idle_media_prev")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = GlassWhite,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    ObsidianPlayPauseButton(isPlaying, onPlayPause, "idle_media_play_pause", 54.dp)
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .photonLuminousTouch(pressScale = 0.90f)
                            .testTag("idle_media_next")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SkipNext,
                            contentDescription = "Next track",
                            tint = GlassWhite,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevTrack,
                        modifier = Modifier.size(44.dp).clip(CircleShape)
                            .photonLuminousTouch(pressScale = 0.90f)
                            .testTag("active_media_prev")
                    ) {
                        Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous track",
                            tint = GlassWhite, modifier = Modifier.size(26.dp))
                    }
                    ObsidianPlayPauseButton(isPlaying, onPlayPause, "active_media_play_pause", 52.dp)
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier.size(44.dp).clip(CircleShape)
                            .photonLuminousTouch(pressScale = 0.90f)
                            .testTag("active_media_next")
                    ) {
                        Icon(Icons.Outlined.SkipNext, contentDescription = "Next track",
                            tint = GlassWhite, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ObsidianPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    testTag: String,
    size: Dp
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size).testTag(testTag),
        shape = CircleShape,
        color = Color.White,
        contentColor = Color(0xFF071016),
        shadowElevation = 10.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(size * 0.58f)
            )
        }
    }
}

@Composable
private fun CockpitWavyProgressBar(
    positionSec: Int,
    durationSec: Int,
    isPlaying: Boolean,
    accent: Color,
    onSeek: (Int) -> Unit
) {
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val targetAmplitude = if (isPlaying) 1f else 0.72f
    val animatedAmplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = tween(480, easing = LivingFlow.LaminarEasing),
        label = "cockpitWaveAmplitude"
    )
    val transition = rememberInfiniteTransition(label = "cockpitWavePhase")
    val animatedPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "cockpitWavePhaseValue"
    )
    val amplitude = if (reducedMotion) targetAmplitude else animatedAmplitude
    val phase = if (reducedMotion) 0f else animatedPhase
    val progress = (positionSec.toFloat() / durationSec.coerceAtLeast(1)).coerceIn(0f, 1f)

    Canvas(
        modifier = Modifier.fillMaxWidth().height(42.dp)
            .pointerInput(durationSec) {
                detectTapGestures { point ->
                    onSeek((point.x / size.width.coerceAtLeast(1).toFloat() * durationSec.toFloat()).toInt().coerceIn(0, durationSec))
                }
            }
            .pointerInput(durationSec) {
                detectDragGestures { change, _ ->
                    onSeek((change.position.x / size.width.coerceAtLeast(1).toFloat() * durationSec.toFloat()).toInt().coerceIn(0, durationSec))
                    change.consume()
                }
            }
    ) {
        val centerY = size.height / 2f
        val progressX = size.width * progress
        val step = 3.dp.toPx()
        drawLine(GlassWhite.copy(alpha = 0.16f), Offset(0f, centerY), Offset(size.width, centerY), 2.dp.toPx(), cap = StrokeCap.Round)

        val layers = listOf(
            Triple(9.dp.toPx(), 4.dp.toPx(), 0.16f),
            Triple(5.dp.toPx(), 2.8.dp.toPx(), 0.40f),
            Triple(2.dp.toPx(), 1.8.dp.toPx(), 0.96f)
        )
        layers.forEachIndexed { index, layer ->
            fun waveY(x: Float): Float {
                val angle = (x / size.width.coerceAtLeast(1f) * 5.5f * 2f * PI).toFloat() + phase + index * 0.65f
                return centerY + sin(angle) * layer.first * amplitude
            }

            val fullWave = Path()
            var x = 0f
            while (x <= size.width) {
                val y = waveY(x)
                if (x == 0f) fullWave.moveTo(x, y) else fullWave.lineTo(x, y)
                x += step
            }
            fullWave.lineTo(size.width, waveY(size.width))
            drawPath(fullWave, accent.copy(alpha = 0.22f), style = Stroke(width = layer.second, cap = StrokeCap.Round))

            val activeWave = Path()
            x = 0f
            while (x <= progressX) {
                val y = waveY(x)
                if (x == 0f) activeWave.moveTo(x, y) else activeWave.lineTo(x, y)
                x += step
            }
            if (progressX > 0f) activeWave.lineTo(progressX, waveY(progressX))
            if (progressX > 0f) {
                drawPath(activeWave, accent.copy(alpha = layer.third), style = Stroke(width = layer.second, cap = StrokeCap.Round))
            }
        }
        drawCircle(GlassWhite, 8.dp.toPx(), Offset(progressX, centerY), style = Stroke(width = 2.dp.toPx()))
        drawCircle(accent, 5.dp.toPx(), Offset(progressX, centerY))
    }
}

@Composable
private fun GlowPlayPauseOrb(
    isPlaying: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    size: androidx.compose.ui.unit.Dp = 54.dp
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .size(size)
            .minimumInteractiveComponentSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.45f), Color.Transparent),
                        radius = this.size.maxDimension * 0.90f
                    )
                )
            }
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        GlassWhite.copy(alpha = 0.24f),
                        accent.copy(alpha = 0.36f),
                        DeepBlue.copy(alpha = 0.75f)
                    )
                )
            )
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                    listOf(GlassWhite.copy(alpha = 0.80f), accent, IceBlue)
                ),
                shape = CircleShape
            )
            .auvionyxBounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = GlassWhite,
            modifier = Modifier.size(26.dp)
        )
    }
}

/**
 * Immersive Idle Cockpit Bottom-Center Floating Next-Turn & ETA Fluid Cloud Pill:
 * Contracts smoothly when cruising and expands cleanly for imminent maneuvers.
 */
@Composable
fun IdleNextTurnPill(
    nextTurnDistance: String,
    remainingMinutes: Int,
    remainingDistanceKm: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nextTurnRoad: String? = null,
    nextTurnInstruction: String = ""
) {
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val imminentManeuver = nextTurnDistance.trim().endsWith(" m", ignoreCase = true)
    var userExpanded by remember { mutableStateOf(false) }
    val expanded = (userExpanded || imminentManeuver) && !nextTurnRoad.isNullOrBlank()
    val pillRadius by animateDpAsState(
        targetValue = if (expanded) 24.dp else 34.dp,
        animationSpec = if (reducedMotion) tween(0) else tween(
            durationMillis = LivingFlow.CompactDurationMs,
            easing = LivingFlow.LaminarEasing
        ),
        label = "idlePillCorner"
    )

    Surface(
        modifier = modifier
            .testTag("idle_next_turn_pill")
            .clip(RoundedCornerShape(pillRadius))
            .animateContentSize(
                animationSpec = if (reducedMotion) tween(0) else LivingFlow.LaminarSizeSpec
            )
            .drawBehind {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height),
                        radius = size.width * 0.55f
                    ),
                    cornerRadius = CornerRadius(pillRadius.toPx(), pillRadius.toPx())
                )
            }
            .photonLuminousTouch(
                pressScale = 0.96f,
                onClick = {
                    if (!nextTurnRoad.isNullOrBlank() && !userExpanded) {
                        userExpanded = true
                    } else {
                        onClick()
                    }
                }
            ),
        color = Color(0xBA040911),
        shape = RoundedCornerShape(pillRadius),
        border = BorderStroke(
            0.9.dp,
            Brush.horizontalGradient(
                listOf(
                    GlassWhite.copy(alpha = 0.24f),
                    accent.copy(alpha = 0.65f),
                    GlassWhite.copy(alpha = 0.24f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = maneuverIcon(nextTurnInstruction),
                        contentDescription = "Next turn",
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                    AnimatedContent(
                        targetState = nextTurnDistance,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                fadeIn(tween(LivingFlow.CompactDurationMs, easing = LivingFlow.LaminarEasing)) togetherWith
                                    fadeOut(tween(180, easing = LivingFlow.LaminarEasing))
                            }
                        },
                        label = "idleTurnDistance"
                    ) { dist ->
                        Text(
                            text = dist,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = GlassWhite
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(GlassWhite.copy(alpha = 0.22f))
                )

                Text(
                    text = if (remainingMinutes > 0) {
                        "$remainingMinutes min  ·  ${formatNavigationDistance(remainingDistanceKm)}"
                    } else {
                        "Route Ready"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(LivingFlow.CompactDurationMs, easing = LivingFlow.LaminarEasing)) +
                    fadeIn(tween(LivingFlow.CompactDurationMs, easing = LivingFlow.LaminarEasing)),
                exit = shrinkVertically(tween(200, easing = LivingFlow.LaminarEasing)) +
                    fadeOut(tween(160, easing = LivingFlow.LaminarEasing))
            ) {
                Text(
                    text = "${nextTurnInstruction.ifBlank { nextTurnRoad.orEmpty() }} · Tap again for Maps",
                    style = MaterialTheme.typography.labelMedium,
                    color = IceBlue
                )
            }
        }
    }
}
