package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi

/**
 * Lab-only GPU composition test. The RenderEffect input is the texture view's own
 * RenderNode, not a screenshot. Some OEMs may not expose usable texture content.
 * Never apply this effect to a navigation surface or map attribution UI.
 */
@RequiresApi(33)
internal object ExperimentalMapRefraction {
    private const val SOURCE = """
        uniform shader scene;
        uniform float2 bounds;
        uniform float maxDisplacement;
        uniform float dispersion;
        half4 main(float2 p) {
            float2 center = bounds * float2(0.5, 0.50);
            float2 extent = bounds * float2(0.34, 0.24);
            float radius = min(extent.x, extent.y) * 0.55;
            float2 delta = p - center;
            float2 q = abs(delta) - extent + radius;
            float d = length(max(q, float2(0.0))) + min(max(q.x,q.y),0.0) - radius;
            if (d > 0.0) return scene.eval(p);
            float bevel = max(1.0, radius * 0.65);
            float edge = 1.0 - smoothstep(0.0, bevel, -d);
            if (edge <= 0.001) return scene.eval(p);
            float2 outside = max(q, float2(0.0));
            float len = length(outside);
            float2 normal = len > 0.001 ? sign(delta)*outside/len :
                (q.x > q.y ? float2(sign(delta.x),0.0) : float2(0.0,sign(delta.y)));
            // Bound displacement in physical pixels so large or high-density displays
            // do not distort roads excessively. Dispersion stays at the curved rim.
            float2 hi = max(bounds-float2(1.0),float2(0.0));
            // Smooth the displacement at the rounded boundary to avoid a hard optical seam.
            float coverage = smoothstep(0.0, 2.5, -d);
            float shift = min(bevel * 0.75, maxDisplacement) * edge * edge * coverage;
            float2 samplePoint = clamp(p - normal * shift, float2(0.0), hi);
            float split = min(shift * 0.065, dispersion) * coverage;
            half4 color = scene.eval(samplePoint);
            half red = color.r;
            half blue = color.b;
            if (split > 0.25) {
                red = scene.eval(clamp(samplePoint + normal * split,float2(0.0),hi)).r;
                blue = scene.eval(clamp(samplePoint - normal * split,float2(0.0),hi)).b;
            }
            half3 refracted = min(half3(red,color.g,blue),half3(color.a));
            float light = clamp(dot(normal,float2(-0.6,-0.8)),0.0,1.0);
            float rim = exp(-abs(d+1.5)/max(1.0,bevel*0.12)) * smoothstep(0.0, 1.5, -d);
            half3 rgb = mix(refracted, half3(0.85,0.94,0.98) * color.a, half(clamp((0.035+edge*light*0.14+rim*0.2)*coverage*edge,0.0,0.4)));
            return half4(rgb,color.a);
        }
    """

    /** An actual RenderNode source, not a screenshot or a simulated gradient. */
    fun createLens(width: Int, height: Int, density: Float): RenderEffect {
        require(width > 0 && height > 0 && width.toLong() * height <= 2_500_000L)
        val shader = RuntimeShader(SOURCE)
        shader.setFloatUniform("bounds", width.toFloat(), height.toFloat())
        val dense = width.toLong() * height > 1_250_000L
        shader.setFloatUniform("maxDisplacement", ((if (dense) 7f else 12f) * density).coerceIn(1f, 32f))
        shader.setFloatUniform("dispersion", if (dense) 0f else 1.5f)
        return RenderEffect.createRuntimeShaderEffect(shader, "scene")
    }

    private fun findTexture(view: View): TextureView? {
        if (view is TextureView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            findTexture(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    fun attach(root: View, report: (String) -> Unit): () -> Unit {
        var target: TextureView? = null
        var lastWidth = -1
        var lastHeight = -1
        var disposed = false
        fun update() {
            if (disposed || root.width <= 0 || root.height <= 0) return
            val texture = findTexture(root)
            if (texture == null || !texture.isHardwareAccelerated || !texture.isAvailable) {
                target?.setRenderEffect(null)
                target = null
                lastWidth = -1
                lastHeight = -1
                report("Texture input unavailable · original map")
                return
            }
            if (texture.width <= 0 || texture.height <= 0) return
            if (texture.width.toLong() * texture.height.toLong() > 2_500_000L) {
                target?.setRenderEffect(null)
                target = null
                lastWidth = -1
                lastHeight = -1
                report("Preview surface exceeds optical budget · original map")
                return
            }
            if (target === texture && lastWidth == texture.width && lastHeight == texture.height) return
            target?.setRenderEffect(null)
            target = texture
            lastWidth = texture.width
            lastHeight = texture.height
            val ok = runCatching {
                texture.setRenderEffect(createLens(texture.width, texture.height, texture.resources.displayMetrics.density))
            }.isSuccess
            if (!ok) texture.setRenderEffect(null)
            report(if (ok) "Effect requested · check the centre lens visually" else "Shader unavailable · original map")
        }
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> update() }
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { update() }
            override fun onViewDetachedFromWindow(v: View) {
                target?.setRenderEffect(null)
                target = null
                lastWidth = -1
                lastHeight = -1
            }
        }
        root.addOnLayoutChangeListener(listener)
        root.addOnAttachStateChangeListener(attachListener)
        val pending = Runnable { update() }
        root.post(pending)
        // Texture availability can lag the first root layout. Retry once only,
        // rather than polling or reading back the map every frame.
        root.postDelayed(pending, 750L)
        return {
            disposed = true
            root.removeCallbacks(pending)
            root.removeOnLayoutChangeListener(listener)
            root.removeOnAttachStateChangeListener(attachListener)
            target?.setRenderEffect(null)
            target = null
        }
    }
}
