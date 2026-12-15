package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import kotlinx.coroutines.delay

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
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = 0.35f + 0.65f * reveal.value
                scaleX = 0.96f + 0.04f * reveal.value
                scaleY = scaleX
                translationY = (1f - reveal.value) * 8.dp.toPx()
            }) {
            LumaNavLogo(contentDescription = "LumaNAV", modifier = Modifier.size(markSize))
            Spacer(Modifier.height(12.dp))
            Text("LumaNAV", color = Color(0xFFE9EEF0), fontFamily = SpaceGroteskFontFamily,
                fontSize = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
        }
    }
}
