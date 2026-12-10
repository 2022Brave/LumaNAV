package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.performance.LocalDisplayPerformance
import com.example.ui.theme.LocalAuvionyxMotion

@Composable
internal fun currentGlassQuality(): GlassQuality {
    val view = LocalView.current
    val perf = LocalDisplayPerformance.current
    return chooseGlassQuality(Build.VERSION.SDK_INT, view.isHardwareAccelerated,
        perf.batterySaver, perf.thermalStatus, LocalAuvionyxMotion.current.reducedMotion, perf.decision.mapFps)
}

// Analytical curved-edge lighting. This does not sample the underlying window.
private const val LENS_SHADER = """
uniform float2 bounds;
uniform float radius;
uniform float3 tint;
half4 main(float2 p) {
    float2 halfSize = bounds * 0.5;
    float2 q = abs(p - halfSize) - max(halfSize - radius, float2(0.0));
    float distance = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    float edge = exp(-abs(distance + 1.5) / max(1.0, radius * 0.11));
    float2 uv = p / max(bounds, float2(1.0));
    float sheen = pow(clamp(1.0 - uv.y, 0.0, 1.0), 5.0);
    float light = clamp(0.35 + (1.0 - uv.x) * 0.40 + sheen * 0.25, 0.0, 1.0);
    float a = clamp(0.09 + 0.09 * sheen + edge * light * 0.43, 0.0, 0.65);
    float3 rgb = mix(tint, float3(0.94, 0.98, 1.0), clamp(edge * 0.77 + sheen * 0.20, 0.0, 1.0));
    return half4(half3(rgb * a), half(a));
}
"""

// Refract an explicitly supplied artwork bitmap, never a captured MapLibre surface.
// Darkening keeps media controls and text in a separate readable foreground layer.
private const val ART_SHADER = """
uniform shader artwork;
uniform float2 bounds;
half4 main(float2 p) {
    float2 uv = p / max(bounds, float2(1.0));
    float2 centered = uv - 0.5;
    float edge = pow(clamp(abs(centered.x) * 2.0, 0.0, 1.0), 3.0);
    float2 warped = p + centered * bounds * (0.12 + edge * 0.08);
    float shift = 1.5 * edge;
    half4 r = artwork.eval(warped + float2(shift, 0.0));
    half4 g = artwork.eval(warped);
    half4 b = artwork.eval(warped - float2(shift, 0.0));
    half3 rgb = half3(r.r, g.g, b.b) * 0.30;
    return half4(rgb, 1.0);
}
"""

@RequiresApi(33)
private object OpticalShaders {
    fun lens(w: Float, h: Float, radius: Float, accent: Color): Paint? = runCatching {
        val shader = RuntimeShader(LENS_SHADER)
        shader.setFloatUniform("bounds", w, h)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("tint", accent.red, accent.green, accent.blue)
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
    }.getOrNull()

    fun artwork(bitmap: Bitmap, w: Float, h: Float): Paint? = runCatching {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        val input = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = maxOf(w / bitmap.width, h / bitmap.height)
        input.setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postTranslate((w - bitmap.width * scale) / 2f, (h - bitmap.height * scale) / 2f)
        })
        val shader = RuntimeShader(ART_SHADER)
        shader.setInputShader("artwork", input)
        shader.setFloatUniform("bounds", w, h)
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
    }.getOrNull()
}

@Composable
internal fun Modifier.opticalGlass(
    radius: Dp, accent: Color, enabled: Boolean = true, artwork: Bitmap? = null
): Modifier {
    if (!enabled) return this
    val quality = currentGlassQuality()
    return drawWithCache {
        // Skip allocation entirely in low-power mode and before layout has a valid size.
        if (quality == GlassQuality.FLAT || !size.width.isFinite() || !size.height.isFinite() ||
            size.width <= 0f || size.height <= 0f) {
            return@drawWithCache onDrawBehind { }
        }
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f).coerceAtLeast(0f)
        val optical = quality == GlassQuality.OPTICAL && Build.VERSION.SDK_INT >= 33
        val lens = if (optical && Build.VERSION.SDK_INT >= 33)
            OpticalShaders.lens(size.width, size.height, corner, accent) else null
        val art = if (optical && Build.VERSION.SDK_INT >= 33 && artwork != null)
            OpticalShaders.artwork(artwork, size.width, size.height) else null
        val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.48f),
            accent.copy(alpha = 0.12f), Color.White.copy(alpha = 0.22f)))
        val fill = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f),
            accent.copy(alpha = 0.09f), Color.Transparent))
        // A failed native draw is not retried on every animation frame. A new
        // cache (size, artwork or quality change) can attempt the shader again.
        var nativeDrawFailed = false
        onDrawBehind {
            var rendered = false
            if (lens != null && !nativeDrawFailed) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    if (native.isHardwareAccelerated) {
                        rendered = runCatching {
                            if (art != null && artwork?.isRecycled == false) native.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, art)
                            native.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, lens)
                        }.isSuccess
                        if (!rendered) nativeDrawFailed = true
                    }
                }
            }
            if (!rendered && quality != GlassQuality.FLAT) {
                drawRoundRect(fill, cornerRadius = CornerRadius(corner))
            }
            if (quality != GlassQuality.FLAT) {
                drawRoundRect(rim, cornerRadius = CornerRadius(corner), style = Stroke(1.dp.toPx()))
            }
        }
    }
}
