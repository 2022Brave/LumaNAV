package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.core.performance.LocalDisplayPerformance
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.ui.theme.ElectricCyan

/** One-shot, local vector animation. Loading failure or reduced motion uses the static check. */
@Composable
internal fun UpdateReadyMotion(reduced: Boolean, modifier: Modifier = Modifier) {
    val perf = LocalDisplayPerformance.current
    val constrained = perf.batterySaver || perf.thermalStatus >= 2 || perf.decision.mapFps <= 30
    if (reduced || constrained) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = ElectricCyan, modifier = modifier)
        return
    }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.luma_update_ready))
    val progress = animateFloatAsState(if (composition == null) 0f else 1f,
        tween(LumaMotionTiming.REVEAL, easing = LumaMotion.LaminarEasing), label = "readyMotion")
    if (composition == null) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = ElectricCyan, modifier = modifier)
    } else {
        LottieAnimation(composition = composition, progress = { progress.value }, modifier = modifier)
    }
}
