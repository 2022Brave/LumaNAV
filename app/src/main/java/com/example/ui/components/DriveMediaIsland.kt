package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.viewmodel.MediaPlayerState

/** One responsive media island in both cockpit orientations. Playback callbacks are shared
 * with Music. Expansion is optional and disabled by the caller during driving focus. */
@Composable
internal fun DriveMediaIsland(state: MediaPlayerState, accent: Color, expanded: Boolean,
    canExpand: Boolean, onExpand: () -> Unit, onOpenMusic: () -> Unit,
    onPrevious: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit,
    modifier: Modifier = Modifier) {
    val track = state.currentTrack
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = Color(0xED101418),
        border = androidx.compose.foundation.BorderStroke(0.8.dp, GlassWhite.copy(alpha = 0.20f))) {
        // Avoid recompiling AGSL every time the morphing island changes size.
        BoxWithConstraints(Modifier.fillMaxSize().opticalGlass(24.dp, accent, allowOptical = false)
            .padding(horizontal = 5.dp, vertical = 3.dp)) {
            val wide = maxWidth >= 400.dp
            val showArt = maxWidth >= 320.dp
            val showExpand = canExpand && wide
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (showArt) MediaArtworkTile(state.externalArtwork, track, state.isExternalSessionActive,
                        accent, 12.dp, Modifier.size(if (wide) 46.dp else 38.dp).clickable(onClick = onOpenMusic))
                    Column(Modifier.weight(1f).clickable(onClick = if (canExpand && !wide) onExpand else onOpenMusic)
                        .padding(start = 5.dp), verticalArrangement = Arrangement.Center) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = GlassWhite,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(state.externalAppLabel, track.artist.takeIf { it.isNotBlank() }).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall, color = TextSecondary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp).testTag("precision_media_prev")) {
                        Icon(Icons.Outlined.SkipPrevious, "Previous track", tint = GlassWhite)
                    }
                    Surface(onClick = onPlayPause, color = GlassWhite, shape = CircleShape,
                        modifier = Modifier.size(48.dp).testTag("precision_media_play_pause")) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (state.isPlaying) "Pause" else "Play", tint = Color.Black)
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp).testTag("precision_media_next")) {
                        Icon(Icons.Outlined.SkipNext, "Next track", tint = GlassWhite)
                    }
                    if (showExpand) IconButton(onClick = onExpand, modifier = Modifier.size(48.dp)) {
                        Icon(if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp,
                            if (expanded) "Collapse media" else "Expand media", tint = accent)
                    }
                }
                AnimatedVisibility(expanded && canExpand, enter = fadeIn(tween(if (reduced) 0 else 170)),
                    exit = fadeOut(tween(if (reduced) 0 else 100))) {
                    val duration = if (state.isExternalSessionActive) state.externalDurationSec ?: 0
                        else if (state.userStartedLocalPlayback) track.durationSec.coerceAtLeast(0) else 0
                    val position = state.effectivePositionSec.coerceAtLeast(0)
                    val fraction = if (duration > 0 && state.hasKnownMediaPosition)
                        (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    Row(Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (state.hasKnownMediaPosition) formatDuration(position) else "—:—", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(GlassWhite.copy(alpha = 0.14f))) {
                            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(accent))
                        }
                        Text(if (duration > 0) formatDuration(duration) else "—:—", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
