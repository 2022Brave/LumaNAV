package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Luma Continuity Motion: move one live composition between responsive slots.
 * The current lambda is updated without recreating the movable composition. */
@Composable
internal fun <T> rememberMovableSlot(content: @Composable (T) -> Unit): @Composable (T) -> Unit {
    val latest by rememberUpdatedState(content)
    return remember { movableContentOf<T> { value -> latest(value) } }
}

internal object LumaContinuityPolicy {
    const val durationMs = LumaMotionTiming.STANDARD
    fun shouldAnimate(previousWide: Boolean, wide: Boolean, allowed: Boolean) =
        allowed && previousWide != wide
}

@Composable
internal fun rememberLumaContinuityMotion(wide: Boolean, allowed: Boolean): State<Float> {
    val progress = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(wide) }
    LaunchedEffect(wide, allowed) {
        val changed = LumaContinuityPolicy.shouldAnimate(previous, wide, allowed)
        previous = wide
        if (changed) {
            // A rapid rotation reversal must not flash back to the initial opacity.
            // Continue the interrupted animation from its existing visual progress.
            if (progress.value >= 0.999f) progress.snapTo(0f)
            val duration = (LumaContinuityPolicy.durationMs * (1f - progress.value)).toInt().coerceIn(80, LumaContinuityPolicy.durationMs)
            // Keep the brand easing on the first transition. An interrupted
            // transition settles with a critically damped spring instead.
            val interrupted = progress.value > 0.001f
            progress.animateTo(1f, if (interrupted)
                androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 420f)
            else tween(duration, easing = LumaMotion.LaminarEasing))
        } else progress.snapTo(1f)
    }
    return progress.asState()
}

/** Transform only the destination chrome. No screenshots, duplicate maps, blur or animated nav text. */
internal fun Modifier.lumaContinuityChrome(progress: State<Float>, landscape: Boolean): Modifier =
    graphicsLayer {
        val remaining = (1f - progress.value).coerceIn(0f,1f)
        // A common transform across both slots avoids a diagonal jump when rotation
        // reverses mid-transition. The movable composition remains the same instance.
        val settle = 1f - 0.025f * remaining
        scaleX = settle
        scaleY = settle
        // Keep glass chrome opaque during reparenting to avoid a visible flash.
        alpha = 1f
    }
