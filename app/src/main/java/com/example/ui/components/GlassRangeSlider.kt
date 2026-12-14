package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxMotion

/** Native Slider retains range semantics, drag handling and accessibility.
 *  Fixed thumb layout prevents the track from changing width while dragging.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassRangeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    prominent: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val dragging by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = dragging || pressed
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val width by animateDpAsState(if (active) 30.dp else if (prominent) 24.dp else 18.dp,
        if (reduced) tween(0) else LumaMotion.JellyWidthSpring, label = "glassSliderWidth")
    val height by animateDpAsState(if (active) 16.dp else if (prominent) 24.dp else 18.dp,
        if (reduced) tween(0) else LumaMotion.JellyHeightSpring, label = "glassSliderHeight")
    Slider(
        value = value.coerceIn(valueRange),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        interactionSource = interaction,
        enabled = enabled,
        colors = SliderDefaults.colors(activeTrackColor = accent, inactiveTrackColor = GlassWhite.copy(alpha = 0.18f)),
        modifier = modifier.heightIn(min = 48.dp),
        thumb = {
            Box(Modifier.size(34.dp, 26.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Box(Modifier.size(width, height).clip(RoundedCornerShape(50))
                    .background(if (prominent) GlassWhite else Color(0xFFD3DDE0))
                    .opticalGlass(16.dp, accent, enabled = !active, allowOptical = false))
            }
        }
    )
}
