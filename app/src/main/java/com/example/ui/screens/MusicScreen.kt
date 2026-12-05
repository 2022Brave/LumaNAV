package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import kotlin.math.sin
import com.example.ui.components.LivingFlow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.palette.graphics.Palette
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaAppSource
import com.example.data.model.MediaTrack
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.AlbumArtworkArt
import com.example.ui.components.GlassCard
import com.example.ui.components.ServiceStateBadge
import com.example.ui.components.formatDuration
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MediaPlayerState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicScreen(
    isLandscapeWide: Boolean,
    settings: AuvionyxSettingsState,
    mediaState: MediaPlayerState,
    onSelectSource: (MediaAppSource) -> Unit,
    onSelectTrack: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSeek: (Int) -> Unit,
    onToggleAdaptiveColors: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val track = mediaState.currentTrack
    val duration = track.durationSec.coerceAtLeast(1)
    val artwork = mediaState.externalArtwork
    val paletteColors by produceState(
        initialValue = ObsidianPaletteColors(),
        key1 = artwork
    ) {
        value = if (artwork == null) {
            ObsidianPaletteColors()
        } else {
            withContext(Dispatchers.Default) {
                val palette = Palette.from(artwork).generate()
                ObsidianPaletteColors(
                    dominant = Color(palette.darkVibrantSwatch?.rgb
                        ?: palette.darkMutedSwatch?.rgb ?: 0xFF002B36.toInt()),
                    secondary = Color(palette.darkMutedSwatch?.rgb
                        ?: palette.darkVibrantSwatch?.rgb ?: 0xFF001820.toInt()),
                    accent = Color(palette.vibrantSwatch?.rgb
                        ?: palette.lightVibrantSwatch?.rgb ?: 0xFF00D9F5.toInt())
                )
            }
        }
    }
    val panelTop by animateColorAsState(paletteColors.dominant, tween(450), label = "obsidianPanelTop")
    val panelBottom by animateColorAsState(paletteColors.secondary, tween(450), label = "obsidianPanelBottom")
    val mediaAccent by animateColorAsState(paletteColors.accent, tween(450), label = "obsidianMediaAccent")

    Box(modifier = modifier.fillMaxSize().then(if (isLandscapeWide) Modifier.statusBarsPadding() else Modifier).background(Color.Black)) {
        if (isLandscapeWide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(0.48f).fillMaxHeight()) {
                    Crossfade(targetState = artwork, animationSpec = tween(350), label = "musicFullBleedArt") { image ->
                        if (image != null) {
                            Image(image.asImageBitmap(), "Album artwork", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            AlbumArtworkArt(track.artVariant, mediaAccent, 0.dp, Modifier.fillMaxSize())
                        }
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.58f to panelTop.copy(alpha = 0.42f),
                                1f to panelTop
                            )
                        )
                    )
                }
                Column(
                    Modifier.weight(0.52f).fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(panelTop, panelBottom, Color.Black)))
                        .background(Brush.radialGradient(listOf(mediaAccent.copy(alpha = 0.10f), Color.Transparent)))
                        .padding(start = 12.dp, end = 30.dp, top = 22.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        MediaSourcePill(mediaState, track.source.label, mediaAccent)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(track.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, modifier = Modifier.fillMaxWidth().basicMarquee())
                            Text(track.artist, color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.titleMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (track.album.isNotBlank()) Text(track.album, color = Color.White.copy(alpha = 0.58f),
                                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    MusicProgress(mediaState, duration, mediaAccent, onSeek, animatedWave = true)
                    MusicTransport(mediaState, mediaAccent, onToggleShuffle, onPrevTrack, onPlayPause, onNextTrack, onToggleRepeat, large = true)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(0.52f)) {
                    Crossfade(targetState = artwork, animationSpec = tween(350), label = "musicPortraitFullBleedArt") { image ->
                        if (image != null) {
                            Image(image.asImageBitmap(), "Album artwork", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            AlbumArtworkArt(track.artVariant, mediaAccent, 0.dp, Modifier.fillMaxSize())
                        }
                    }
                    Box(Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.54f to panelTop.copy(alpha = 0.24f),
                            1f to panelTop
                        )
                    ))
                    MediaSourcePill(
                        mediaState,
                        if (mediaState.isExternalSessionActive) mediaState.externalAppLabel ?: "NOW PLAYING" else "LUMANAV PLAYER",
                        Color.White
                    )
                }
                Column(
                    Modifier.fillMaxWidth().weight(0.48f)
                        .background(Brush.verticalGradient(listOf(panelTop, panelBottom, Color.Black)))
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(track.title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, modifier = Modifier.fillMaxWidth().basicMarquee())
                        Text(track.artist, color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    MusicProgress(mediaState, duration, mediaAccent, onSeek, animatedWave = true)
                    MusicTransport(mediaState, mediaAccent, onToggleShuffle, onPrevTrack, onPlayPause, onNextTrack, onToggleRepeat, large = false)
                }
            }
        }
    }
}

private data class ObsidianPaletteColors(
    val dominant: Color = Color(0xFF002B36),
    val secondary: Color = Color(0xFF000000),
    val accent: Color = Color(0xFF00D9F5)
)

@Composable
private fun MediaSourcePill(state: MediaPlayerState, fallback: String, accent: Color) {
    Surface(
        modifier = Modifier.padding(start = 20.dp, top = 18.dp),
        color = Color.Black.copy(alpha = 0.34f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Text(
            text = if (state.isExternalSessionActive) state.externalAppLabel ?: fallback else fallback,
            color = Color.White.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun MusicArtwork(track: MediaTrack, state: MediaPlayerState, modifier: Modifier = Modifier, landscape: Boolean = false) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF090E16))
            .then(
                Modifier.background(
                    Brush.linearGradient(
                        listOf(GlassWhite.copy(alpha = 0.06f), ElectricCyan.copy(alpha = 0.04f))
                    )
                )
            )
    ) {
        val artwork = state.externalArtwork
        if (artwork != null) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = "Album artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (landscape && state.isPlaying) {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.radialGradient(listOf(track.adaptiveColor.copy(alpha = 0.42f), Color(0xFF030609)))
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = track.adaptiveColor.copy(alpha = 0.7f), modifier = Modifier.size(72.dp))
            }
        } else {
            AlbumArtworkArt(
                artVariant = track.artVariant,
                accentColor = track.adaptiveColor,
                cornerRadius = 20.dp,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MusicProgress(
    state: MediaPlayerState,
    duration: Int,
    accent: Color,
    onSeek: (Int) -> Unit,
    animatedWave: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (animatedWave) {
            WavyMusicProgressBar(state, duration, accent, onSeek)
        } else Slider(
            value = state.effectivePositionSec.toFloat().coerceIn(0f, duration.toFloat()),
            onValueChange = { onSeek(it.toInt()) },
            valueRange = 0f..duration.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = GlassWhite,
                activeTrackColor = accent,
                inactiveTrackColor = GlassWhite.copy(alpha = 0.18f)
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(state.effectivePositionSec), style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}


@Composable
private fun WavyMusicProgressBar(
    state: MediaPlayerState,
    duration: Int,
    accent: Color,
    onSeek: (Int) -> Unit
) {
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val targetAmplitude = if (state.isPlaying) 1f else 0.72f
    val animatedAmplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = tween(480, easing = LivingFlow.LaminarEasing),
        label = "musicWaveAmplitude"
    )
    val transition = rememberInfiniteTransition(label = "musicWavePhase")
    val animatedPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "musicWavePhaseValue"
    )
    val amplitude = if (reducedMotion) targetAmplitude else animatedAmplitude
    val phase = if (reducedMotion) 0f else animatedPhase
    val progress = (state.effectivePositionSec.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f)

    Canvas(
        modifier = Modifier.fillMaxWidth().height(42.dp)
            .pointerInput(duration) {
                detectTapGestures { point ->
                    onSeek((point.x / size.width.coerceAtLeast(1).toFloat() * duration.toFloat()).toInt().coerceIn(0, duration))
                }
            }
            .pointerInput(duration) {
                detectDragGestures { change, _ ->
                    onSeek((change.position.x / size.width.coerceAtLeast(1).toFloat() * duration.toFloat()).toInt().coerceIn(0, duration))
                    change.consume()
                }
            }
    ) {
        val centerY = size.height / 2f
        val progressX = size.width * progress
        val step = 3.dp.toPx()
        drawLine(
            color = GlassWhite.copy(alpha = 0.16f),
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        val layers = listOf(
            Triple(10.dp.toPx(), 4.dp.toPx(), 0.16f),
            Triple(6.dp.toPx(), 2.8.dp.toPx(), 0.38f),
            Triple(2.2.dp.toPx(), 1.8.dp.toPx(), 0.96f)
        )
        layers.forEachIndexed { index, layer ->
            fun waveY(x: Float): Float {
                val angle = (x / size.width.coerceAtLeast(1f) * 5.5f * 6.2831855f) + phase + index * 0.7f
                return centerY + sin(angle) * layer.first * amplitude
            }

            // Keep a dim waveform visible across the entire track, not just the played segment.
            val fullWave = Path()
            var x = 0f
            while (x <= size.width) {
                val y = waveY(x)
                if (x == 0f) fullWave.moveTo(x, y) else fullWave.lineTo(x, y)
                x += step
            }
            fullWave.lineTo(size.width, waveY(size.width))
            drawPath(
                fullWave,
                accent.copy(alpha = 0.22f),
                style = Stroke(width = layer.second, cap = StrokeCap.Round)
            )

            // Brighten the played section while retaining the same animated wave geometry.
            val activeWave = Path()
            x = 0f
            while (x <= progressX) {
                val y = waveY(x)
                if (x == 0f) activeWave.moveTo(x, y) else activeWave.lineTo(x, y)
                x += step
            }
            if (progressX > 0f) activeWave.lineTo(progressX, waveY(progressX))
            if (progressX > 0f) {
                drawPath(
                    activeWave,
                    accent.copy(alpha = layer.third),
                    style = Stroke(width = layer.second, cap = StrokeCap.Round)
                )
            }
        }
        drawCircle(
            color = GlassWhite.copy(alpha = 0.95f),
            radius = 8.dp.toPx(),
            center = Offset(progressX, centerY),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(progressX, centerY))
    }
}

@Composable
private fun MusicTransport(
    mediaState: MediaPlayerState,
    accent: Color,
    onToggleShuffle: () -> Unit,
    onPrevTrack: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleRepeat: () -> Unit,
    large: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevTrack, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(large.let { if (it) 34.dp else 30.dp }))
        }
        Surface(
            onClick = onPlayPause,
            modifier = Modifier.padding(horizontal = 22.dp).size(if (large) 64.dp else 60.dp),
            shape = CircleShape,
            color = Color.White,
            contentColor = Color(0xFF071016),
            shadowElevation = 12.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (mediaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (mediaState.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(if (large) 36.dp else 33.dp)
                )
            }
        }
        IconButton(onClick = onNextTrack, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(large.let { if (it) 34.dp else 30.dp }))
        }
    }
}

