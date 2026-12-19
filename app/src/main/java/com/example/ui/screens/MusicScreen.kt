package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import com.example.ui.components.rememberMovableSlot
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlin.math.sin
import com.example.ui.components.LivingFlow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.example.ui.components.GlassRangeSlider
import com.example.ui.components.opticalGlass
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Rect
import com.example.ui.components.GlassBackdropAlignment
import com.example.core.performance.LocalDisplayPerformance
import com.example.ui.components.LumaMotionTiming
import com.example.ui.components.LumaMotion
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
import com.example.ui.theme.readableCockpitAccent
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
    onChromeInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val perf = LocalDisplayPerformance.current
    val constrained = perf.batterySaver || perf.thermalStatus >= 2 || perf.decision.mapFps <= 30
    val colorDuration = LumaMotionTiming.duration(LumaMotionTiming.REVEAL, reducedMotion, constrained)
    var sourceBounds by remember { mutableStateOf<Rect?>(null) }
    val track = mediaState.currentTrack
    val duration = if (mediaState.isExternalSessionActive) mediaState.externalDurationSec ?: 0
        else if (mediaState.userStartedLocalPlayback) track.durationSec else 0
    val artwork = mediaState.externalArtwork
    val paletteColors by produceState(
        initialValue = ObsidianPaletteColors(),
        key1 = artwork
    ) {
        value = if (artwork == null || artwork.isRecycled) {
            ObsidianPaletteColors()
        } else {
            withContext(Dispatchers.Default) {
                val palette = runCatching { Palette.from(artwork).maximumColorCount(16).resizeBitmapArea(16384).generate() }.getOrNull()
                ObsidianPaletteColors(
                    dominant = Color(palette?.darkVibrantSwatch?.rgb
                        ?: palette?.darkMutedSwatch?.rgb ?: 0xFF002B36.toInt()),
                    secondary = Color(palette?.darkMutedSwatch?.rgb
                        ?: palette?.darkVibrantSwatch?.rgb ?: 0xFF001820.toInt()),
                    accent = Color(palette?.vibrantSwatch?.rgb
                        ?: palette?.lightVibrantSwatch?.rgb ?: 0xFF00D9F5.toInt())
                )
            }
        }
    }
    val backdrop = artwork?.takeUnless { it.isRecycled }
    val panelTop by animateColorAsState(if (settings.useAdaptiveAlbumColors) paletteColors.dominant.copy(alpha = 0.22f) else Color.Black, tween(colorDuration, easing = LumaMotion.LaminarEasing), label = "obsidianPanelTop")
    val panelBottom by animateColorAsState(if (settings.useAdaptiveAlbumColors) paletteColors.secondary.copy(alpha = 0.12f) else Color.Black, tween(colorDuration, easing = LumaMotion.LaminarEasing), label = "obsidianPanelBottom")
    val targetAccent = readableCockpitAccent(if (settings.useAdaptiveAlbumColors) paletteColors.accent else LocalAuvionyxPalette.current.accentPrimary, settings.daylightHighContrast)
    val mediaAccent by animateColorAsState(targetAccent, tween(colorDuration, easing = LumaMotion.LaminarEasing), label = "obsidianMediaAccent")

    Box(
        modifier = modifier.fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val origin = coordinates.positionInRoot()
                sourceBounds = Rect(origin.x, origin.y, origin.x + coordinates.size.width, origin.y + coordinates.size.height)
            }
            .background(Brush.verticalGradient(listOf(panelTop, panelBottom, Color.Black)))
            .pointerInput(isLandscapeWide) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) onChromeInteraction()
                    }
                }
            }
    ) {
        if (settings.useAdaptiveAlbumColors && backdrop != null && !constrained) {
            // One actual scene source in both orientations. Transport optics share its
            // center crop instead of stretching an unrelated copy into each control.
            Image(backdrop.asImageBitmap(), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            val scrim = if (isLandscapeWide) Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = .18f), .40f to Color.Black.copy(alpha = .60f),
                .68f to Color.Black.copy(alpha = .84f), 1f to Color.Black.copy(alpha = .92f))
            else Brush.verticalGradient(0f to Color.Black.copy(alpha = .45f), .48f to Color.Black.copy(alpha = .74f),
                1f to Color.Black.copy(alpha = .96f))
            Box(Modifier.fillMaxSize().background(scrim))
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 360.dp || maxWidth < 340.dp
            val sideBySide = isLandscapeWide && maxWidth >= 420.dp
            val artSize = if (sideBySide) minOf(maxWidth * 0.46f, maxWidth - 238.dp, maxHeight - 4.dp, 520.dp)
                else minOf(maxWidth * 0.94f, maxHeight * if (compact) 0.27f else 0.49f, 420.dp)
            val animatedArtSize by animateDpAsState(artSize.coerceAtLeast(1.dp),
                animationSpec = androidx.compose.animation.core.tween(
                    LumaMotionTiming.duration(LumaMotionTiming.STANDARD, reducedMotion, constrained),
                    easing = com.example.ui.components.LumaMotion.LaminarEasing), label = "LumaContinuityArtwork")
            val art = rememberMovableSlot<Unit> {
                com.example.ui.components.MediaArtworkTile(
                    artwork, track, mediaState.isExternalSessionActive,
                    mediaAccent, 18.dp, Modifier.fillMaxSize())
            }
            val details: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MediaSourcePill(mediaState, if (mediaState.userStartedLocalPlayback) "LumaNAV player" else "No active player", mediaAccent)
                    Text(track.title, color = GlassWhite, fontSize = if (compact) 23.sp else 30.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = Color.White.copy(alpha = 0.90f),
                        style = MaterialTheme.typography.titleMedium, fontSize = if (compact) 16.sp else 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!compact && track.album.isNotBlank()) Text(track.album,
                        color = Color.White.copy(alpha = 0.58f), style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val largeControls = if (sideBySide) maxWidth - artSize >= 260.dp else maxWidth >= 320.dp
            val controls = rememberMovableSlot<Unit> {
                MusicProgress(mediaState, duration, mediaAccent, onSeek, animatedWave = false)
                // Stable optical tint prevents rebuilding the runtime shader on every color-animation frame.
                MusicTransport(mediaState, targetAccent, onToggleShuffle, onPrevTrack, onPlayPause, onNextTrack, onToggleRepeat,
                    large = largeControls, adaptiveArtwork = backdrop.takeIf { settings.useAdaptiveAlbumColors && !constrained },
                    sourceBounds = sourceBounds)
            }
            if (sideBySide) {
                Row(Modifier.fillMaxSize().padding(horizontal = if (compact) 5.dp else 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 20.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(animatedArtSize).clip(RoundedCornerShape(14.dp))) { art(Unit) }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(
                            if (compact) 8.dp else 16.dp, Alignment.CenterVertically)) {
                        details()
                        controls(Unit)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = if (compact) 8.dp else 18.dp, vertical = 6.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                    Box(Modifier.size(animatedArtSize).clip(RoundedCornerShape(20.dp))) { art(Unit) }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) { details() }
                    Column(Modifier.fillMaxWidth()) { controls(Unit) }
                }
            }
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
    val track = state.currentTrack
    var draft by remember(track.title, track.artist, duration, state.externalSessionToken, state.externalMediaId, state.externalQueueItemId) { mutableStateOf<Float?>(null) }
    val hasDuration = duration > 0
    val canSeek = state.canSeekMedia && hasDuration
    val sliderMax = duration.coerceAtLeast(1)
    val elapsed = state.effectivePositionSec.coerceAtLeast(0)
    val displayed = if (hasDuration) draft ?: elapsed.toFloat().coerceIn(0f, sliderMax.toFloat()) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        GlassRangeSlider(
            value = displayed,
            onValueChange = { if (canSeek) draft = it },
            onValueChangeFinished = {
                if (canSeek) draft?.let { onSeek(it.toInt().coerceIn(0, duration)) }
                draft = null
            },
            valueRange = 0f..sliderMax.toFloat(),
            accent = accent,
            modifier = Modifier.fillMaxWidth(),
            enabled = canSeek && duration > 1,
            prominent = true
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (state.hasKnownMediaPosition || draft != null) formatDuration(if (hasDuration) displayed.toInt() else elapsed) else "—:—", style = MaterialTheme.typography.labelMedium, color = GlassWhite)
            Text(if (hasDuration) formatDuration(duration) else "—:—", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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
    val targetAmplitude = if (state.isPlaying) 1f else 0.45f
    val amplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = tween(if (reducedMotion) 0 else 480, easing = LivingFlow.LaminarEasing),
        label = "musicWaveAmplitude"
    )
    val phase = if (state.isPlaying && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "musicWavePhase")
        val animatedPhase by transition.animateFloat(
            initialValue = 0f, targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
            label = "musicWavePhaseValue"
        )
        animatedPhase
    } else 0f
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
    large: Boolean,
    adaptiveArtwork: android.graphics.Bitmap? = null,
    sourceBounds: Rect? = null
) {
    var controlOrigin by remember { mutableStateOf<Offset?>(null) }
    val alignment = sourceBounds?.let { source ->
        controlOrigin?.let { origin ->
            GlassBackdropAlignment(source.width, source.height, origin.x-source.left, origin.y-source.top)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.onGloballyPositioned { controlOrigin = it.positionInRoot() }
            .clip(RoundedCornerShape(32.dp)).background(Color(0x99101519))
            .opticalGlass(32.dp, accent, artwork = adaptiveArtwork?.takeUnless { it.isRecycled }, backdrop = alignment)
            .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevTrack, modifier = Modifier.size(if (large) 60.dp else 52.dp)) {
            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(large.let { if (it) 38.dp else 34.dp }))
        }
        Surface(
            onClick = onPlayPause,
            modifier = Modifier.padding(horizontal = if (large) 8.dp else 4.dp).size(if (large) 70.dp else 54.dp),
            shape = CircleShape,
            color = Color.White,
            contentColor = Color(0xFF071016),
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (mediaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (mediaState.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(if (large) 36.dp else 33.dp)
                )
            }
        }
        IconButton(onClick = onNextTrack, modifier = Modifier.size(if (large) 60.dp else 52.dp)) {
            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(large.let { if (it) 38.dp else 34.dp }))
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
private fun MediaSourcePill(
    state: MediaPlayerState,
    fallback: String,
    accent: Color,
    portrait: Boolean = false
) {
    Surface(
        modifier = if (portrait) Modifier.statusBarsPadding().padding(start = 20.dp, top = 8.dp)
            else Modifier.padding(bottom = 3.dp),
        color = Color.Black.copy(alpha = 0.34f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.7.dp, GlassWhite.copy(alpha = 0.12f))
    ) {
        Text(
            text = if (state.isExternalSessionActive) state.externalAppLabel ?: fallback else fallback,
            color = Color.White.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
