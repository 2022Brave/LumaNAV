package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaTrack
import com.example.ui.theme.LocalAuvionyxMotion

private data class ArtworkFrame(val bitmap: Bitmap?, val variant: Int?, val color: Color)

@Composable
internal fun MediaArtworkTile(artwork: Bitmap?, track: MediaTrack, external: Boolean,
    accent: Color, radius: Dp, modifier: Modifier = Modifier) {
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val frame = ArtworkFrame(artwork?.takeUnless { it.isRecycled },
        track.artVariant.takeIf { !external && track.id != "idle_none" },
        if (!external) track.adaptiveColor else Color.Transparent)
    Box(modifier.clip(RoundedCornerShape(radius)).background(Color(0xFF11191F))) {
        Crossfade(targetState = frame, animationSpec = tween(if (reduced) 0 else 220,
            easing = LumaMotion.LaminarEasing), label = "sharedMediaArtwork") { item ->
            val image = item.bitmap
            if (image != null && !image.isRecycled) {
                Image(image.asImageBitmap(), "Album artwork", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize())
            } else if (item.variant != null) {
                AlbumArtworkArt(item.variant, item.color, radius, Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.MusicNote, "No album artwork", tint = accent, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
