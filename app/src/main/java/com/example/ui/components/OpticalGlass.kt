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
        perf.batterySaver, perf.thermalStatus, LocalAuvionyxMotion.current.reducedMotion, perf.decision.mapFps,
        minOf(perf.decision.requestedHz.takeIf { it > 0f } ?: perf.activeHz,
            perf.activeHz.takeIf { it.isFinite() && it > 0f } ?: perf.decision.requestedHz))
}

// Original native implementation inspired by Liquid Glass UI's documented
// curved rim and restrained glass controls (https://liquidglass.onemorethink.dev/docs/card).
// Only supplied artwork is sampled; this is not a live window backdrop filter.
private const val GLASS_GEOMETRY = """
uniform float2 bounds;
uniform float radius;
uniform float bevel;
float sd(float2 p) {
    float2 h = bounds * 0.5;
    float2 q = abs(p - h) - max(h - radius, float2(0.0));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}
float2 edgeNormal(float2 p) {
    float2 delta = p - bounds * 0.5;
    float2 q = abs(delta) - max(bounds * 0.5 - radius, float2(0.0));
    float2 outside = max(q, float2(0.0));
    float len = length(outside);
    if (len > 0.001) return sign(delta) * outside / len;
    if (q.x > q.y) return float2(sign(delta.x), 0.0);
    return float2(0.0, sign(delta.y));
}
float edgeWeight(float d) {
    return 1.0 - smoothstep(0.0, bevel, max(-d, 0.0));
}
"""

private const val LENS_SHADER = GLASS_GEOMETRY + """
uniform float3 tint;
half4 main(float2 p) {
    float d = sd(p);
    float edge = edgeWeight(d);
    float2 n = edge > 0.0 ? edgeNormal(p) : float2(0.0);
    float lit = clamp(dot(n, float2(-0.6, -0.8)), 0.0, 1.0);
    float opposite = clamp(dot(n, float2(0.6, 0.8)), 0.0, 1.0);
    float crest = exp(-abs(d + 1.5) / max(1.0, bevel * 0.13));
    float sheen = pow(clamp(1.0 - p.y / max(bounds.y, 1.0), 0.0, 1.0), 4.0);
    float innerCrest = exp(-abs(d + bevel * 0.42) / max(1.0, bevel * 0.16));
    float returnRim = exp(-abs(d + bevel * 0.74) / max(1.0, bevel * 0.11));
    // Keep the centre quiet and concentrate the specular light at the curved rim.
    float fresnel = edge * edge;
    float a = clamp(0.018 + 0.026 * sheen + fresnel * (0.055 + lit * 0.19) +
        crest * (0.035 + lit * 0.18 + opposite * 0.025) + innerCrest * lit * 0.085 +
        returnRim * opposite * 0.035, 0.0, 0.42);
    float3 rgb = mix(float3(0.72, 0.76, 0.79), tint, 0.12);
    rgb = mix(rgb, float3(0.98, 1.0, 1.0), clamp(lit * edge + crest * 0.45, 0.0, 1.0));
    return half4(half3(rgb * a), half(a));
}
"""

private const val ART_SHADER = GLASS_GEOMETRY + """
uniform shader artwork;
uniform float bendLimit;
uniform float chromaLimit;
half3 readableTint(half3 rgb, float rim) {
    float luma = dot(float3(rgb), float3(0.2126, 0.7152, 0.0722));
    // Bright artwork is subdued more strongly to preserve control contrast.
    float transmission = mix(0.32, 0.21, smoothstep(0.12, 0.85, luma));
    return rgb * half(transmission + 0.022 * rim);
}
half4 main(float2 p) {
    float d = sd(p);
    float edge = edgeWeight(d);
    if (edge <= 0.001) return half4(readableTint(artwork.eval(p).rgb, 0.0), 1.0);
    float2 n = edgeNormal(p);
    // Feather the edge before sampling to avoid abrupt colour changes at the clip.
    float coverage = smoothstep(0.0, 1.5, -d);
    float bend = edge * edge * (3.0 - 2.0 * edge) * bendLimit * coverage;
    float2 safeBounds = max(bounds - float2(1.0), float2(0.0));
    float2 warped = clamp(p - n * bend, float2(0.0), safeBounds);
    // Chromatic separation is strongest only at the rim, not across controls.
    float2 shift = n * chromaLimit * edge * edge * edge * coverage;
    half4 g = artwork.eval(warped);
    half red = g.r;
    half blue = g.b;
    if (length(shift) > 0.25) {
        red = artwork.eval(clamp(warped + shift, float2(0.0), safeBounds)).r;
        blue = artwork.eval(clamp(warped - shift, float2(0.0), safeBounds)).b;
    }
    half3 rgb = readableTint(half3(red, g.g, blue), edge * coverage);
    return half4(rgb, 1.0);
}
"""

@RequiresApi(33)
private object OpticalShaders {
    fun lens(w: Float, h: Float, radius: Float, accent: Color): Paint? = runCatching {
        val shader = RuntimeShader(LENS_SHADER)
        shader.setFloatUniform("bounds", w, h)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("bevel", glassBevel(w, h, radius))
        shader.setFloatUniform("tint", accent.red, accent.green, accent.blue)
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
    }.getOrNull()

    fun artwork(bitmap: Bitmap, w: Float, h: Float, radius: Float, backdrop: GlassBackdropAlignment?): Paint? = runCatching {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        val input = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val crop = backdrop?.transform(bitmap.width, bitmap.height)
            ?: GlassBackdropAlignment(w, h, 0f, 0f).transform(bitmap.width, bitmap.height)
            ?: return null
        input.setLocalMatrix(Matrix().apply {
            setScale(crop.scale, crop.scale)
            postTranslate(crop.x, crop.y)
        })
        val shader = RuntimeShader(ART_SHADER)
        shader.setInputShader("artwork", input)
        val optics = artworkOptics(w, h, radius)
        shader.setFloatUniform("bendLimit", optics.bendPx)
        shader.setFloatUniform("chromaLimit", optics.chromaPx)
        shader.setFloatUniform("bounds", w, h)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("bevel", glassBevel(w, h, radius))
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
    }.getOrNull()
}

@Composable
internal fun Modifier.opticalGlass(
    radius: Dp, accent: Color, enabled: Boolean = true, artwork: Bitmap? = null,
    allowOptical: Boolean = true, backdrop: GlassBackdropAlignment? = null,
    allowNativeBackdrop: Boolean = false
): Modifier {
    if (!enabled) return this
    val quality = currentGlassQuality()
    if (quality == GlassQuality.FLAT) return this
    return drawWithCache {
        // Skip allocation entirely in low-power mode and before layout has a valid size.
        if (quality == GlassQuality.FLAT || !size.width.isFinite() || !size.height.isFinite() ||
            size.width <= 0f || size.height <= 0f) {
            return@drawWithCache onDrawBehind { }
        }
        val corner = radius.toPx().takeIf { it.isFinite() }?.coerceIn(0f, size.minDimension / 2f) ?: 0f
        val optical = allowOptical && quality == GlassQuality.OPTICAL && Build.VERSION.SDK_INT >= 33 &&
            opticalLensAllowed(size.width, size.height)
        val lens = if (optical && Build.VERSION.SDK_INT >= 33)
            OpticalShaders.lens(size.width, size.height, corner, accent) else null
        val art = if (optical && Build.VERSION.SDK_INT >= 33 && artwork != null &&
            artworkLensAllowed(size.width, size.height))
            OpticalShaders.artwork(artwork, size.width, size.height, corner, backdrop) else null
        // Only explicitly selected small translucent panels may sample their
        // actual platform backdrop. Never capture map pixels or blur content.
        val nativeBackdrop = if (allowNativeBackdrop && artwork == null && optical && Build.VERSION.SDK_INT >= 37)
            NativeBackdropGlass.create(size.width, size.height, corner) else null
        val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f),
            Color.White.copy(alpha = 0.045f), Color.White.copy(alpha = 0.11f)))
        val fill = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f),
            Color.White.copy(alpha = 0.035f), Color.Transparent))
        // A failed native draw is not retried on every animation frame. A new
        // cache (size, artwork or quality change) can attempt the shader again.
        var nativeDrawFailed = false
        var backdropDrawFailed = false
        onDrawBehind {
            if (nativeBackdrop != null && !backdropDrawFailed && Build.VERSION.SDK_INT >= 37) {
                drawIntoCanvas { canvas ->
                    if (!NativeBackdropGlass.draw(canvas.nativeCanvas,nativeBackdrop)) backdropDrawFailed = true
                }
            }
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
                // Match the optical treatment without a runtime shader on lower
                // performance devices. Keep the thin rim inside the clip.
                val stroke = 0.7.dp.toPx().coerceAtMost(size.minDimension / 2f)
                if (stroke > 0f) {
                    val inset = stroke / 2f
                    drawRoundRect(rim, topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius((corner - inset).coerceAtLeast(0f)), style = Stroke(stroke))
                }
            }
        }
    }
}
