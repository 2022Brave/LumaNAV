package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.graphics.graphicsLayer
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
    // Separate visual scale springs from the fixed native touch/layout bounds.
    // Interruption retargets the current spring instead of restarting the thumb.
    val widthScale = androidx.compose.animation.core.animateFloatAsState(
        if (active) 1f else if (prominent) .8f else .6f,
        if (reduced) tween(0) else spring(dampingRatio = .72f, stiffness = 440f),
        label = "glassSliderWidth")
    val heightScale = androidx.compose.animation.core.animateFloatAsState(
        if (active) .67f else if (prominent) 1f else .75f,
        if (reduced) tween(0) else spring(dampingRatio = .78f, stiffness = 500f),
        label = "glassSliderHeight")
    val trackHeight by animateDpAsState(if (active) 8.dp else 5.dp,
        if (reduced) tween(0) else LumaMotion.JellyHeightSpring, label = "glassTrackHeight")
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
        track = { sliderState ->
            if (prominent && steps == 0) {
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val span = valueRange.endInclusive - valueRange.start
                    val fraction = if (span > 0f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0f
                    val center = size.height / 2f
                    val stroke = trackHeight.toPx()
                    drawLine(GlassWhite.copy(alpha = if (enabled) 0.20f else 0.08f),
                        Offset(0f, center), Offset(size.width, center), stroke, StrokeCap.Round)
                    if (fraction > 0f) drawLine(accent.copy(alpha = if (enabled) 1f else 0.35f),
                        Offset(0f, center), Offset(size.width * fraction, center), stroke, StrokeCap.Round)
                }
            } else SliderDefaults.Track(sliderState = sliderState)
        },
        thumb = {
            Box(Modifier.size(34.dp, 26.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Box(Modifier.size(30.dp, 24.dp).graphicsLayer {
                    scaleX = widthScale.value.coerceIn(.5f, 1.08f)
                    scaleY = heightScale.value.coerceIn(.55f, 1.08f)
                }.clip(RoundedCornerShape(50))
                    .background(if (prominent) GlassWhite else Color(0xFFD3DDE0))
                    .opticalGlass(12.dp, accent, enabled = enabled, allowOptical = false))
            }
        }
    )
}
