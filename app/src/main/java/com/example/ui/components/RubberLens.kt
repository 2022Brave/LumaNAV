package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun rememberRubberLens(selected: Int, count: Int, reduced: Boolean): RubberLensBounds {
    val target = selected.coerceIn(0, (count - 1).coerceAtLeast(0)).toFloat()
    val lead by animateFloatAsState(target, if (reduced) tween(0) else LumaMotion.DockLeadSpring, label = "rubberLead")
    val trail by animateFloatAsState(target, if (reduced) tween(0) else LumaMotion.DockTrailSpring, label = "rubberTrail")
    return RubberLensPolicy.bounds(lead, trail, selected, count)
}

@Composable
internal fun RubberLens(bounds: RubberLensBounds, pitch: Dp, cell: Dp, crossSize: Dp,
    vertical: Boolean, accent: Color) {
    val extent = cell + pitch * (bounds.end - bounds.start)
    val start = pitch * bounds.start
    val shape = RoundedCornerShape(50)
    Box((if (vertical) Modifier.offset(y = start).fillMaxWidth().height(extent)
        else Modifier.offset(x = start).width(extent).height(crossSize))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f),
            accent.copy(alpha = 0.12f), Color.White.copy(alpha = 0.055f))))
        .border(0.8.dp, accent.copy(alpha = 0.32f), shape))
}
