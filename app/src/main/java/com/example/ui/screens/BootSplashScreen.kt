package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LumaNavLogo
import com.example.ui.components.LumaMotion
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.SpaceGroteskFontFamily
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R

@Composable
fun BootSplashScreen(onBootComplete: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val reveal = remember { Animatable(if (reduced) 1f else 0f) }
    val finish by rememberUpdatedState(onBootComplete)
    LaunchedEffect(reduced) {
        if (!reduced && android.os.Build.VERSION.SDK_INT < 31) {
            reveal.animateTo(1f, tween(180, easing = LumaMotion.LaminarEasing))
        } else reveal.snapTo(1f)
        finish()
    }
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        Box(modifier.fillMaxSize().background(Color.Black))
        return
    }
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val markSize = minOf(maxWidth * 0.28f, maxHeight * 0.42f, 132.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LumaNavLogo(contentDescription = "LumaNAV", modifier = Modifier.size(markSize).graphicsLayer {
                val p = reveal.value.coerceIn(0f, 1f)
                alpha = .50f + .50f * p
                scaleX = .94f + .06f * p
                scaleY = scaleX
            })
            Spacer(Modifier.height(10.dp))
            Text("LumaNAV", color = Color(0xFFE9EEF0), fontFamily = SpaceGroteskFontFamily,
                fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp,
                modifier = Modifier.graphicsLayer {
                    val p = ((reveal.value - .18f) / .82f).coerceIn(0f, 1f)
                    alpha = .45f + .55f * p
                    translationY = (1f - p) * 5.dp.toPx()
                })
            Spacer(Modifier.height(12.dp))
            // Never await JSON loading or extend startup just for decoration.
            val composition = if (!reduced) {
                val asset by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.luma_splash_accent))
                asset
            } else null
            Box(Modifier.size(width = 48.dp, height = 9.dp), contentAlignment = Alignment.Center) {
                if (composition != null) {
                    LottieAnimation(composition = composition, progress = { reveal.value.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxSize())
                } else Canvas(Modifier.width(40.dp).height(2.dp)) {
                    val p = reveal.value.coerceIn(0f, 1f)
                    val extent = size.width * (.25f + .75f * p) / 2f
                    drawLine(Color(0xFF00D9F5).copy(alpha = .35f + .55f * p),
                        Offset(center.x - extent, center.y), Offset(center.x + extent, center.y),
                        strokeWidth = size.height, cap = StrokeCap.Round)
                }
            }
        }
    }
}
