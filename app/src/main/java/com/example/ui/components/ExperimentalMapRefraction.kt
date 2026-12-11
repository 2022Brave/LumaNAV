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
            float2 outside = max(q, float2(0.0));
            float len = length(outside);
            float2 normal = len > 0.001 ? sign(delta)*outside/len :
                (q.x > q.y ? float2(sign(delta.x),0.0) : float2(0.0,sign(delta.y)));
            float2 samplePoint = clamp(p - normal * bevel * edge * edge * 0.75,
                float2(0.0), max(bounds-float2(1.0),float2(0.0)));
            half4 color = scene.eval(samplePoint);
            float light = clamp(dot(normal,float2(-0.6,-0.8)),0.0,1.0);
            float rim = exp(-abs(d+1.5)/max(1.0,bevel*0.12));
            half3 rgb = mix(color.rgb, half3(0.85,0.94,0.98), half(clamp(0.035+edge*light*0.14+rim*0.2,0.0,0.4)));
            return half4(rgb,color.a);
        }
    """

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
            if (texture == null || !texture.isHardwareAccelerated) {
                report("Texture input unavailable · original map")
                return
            }
            if (texture.width <= 0 || texture.height <= 0) return
            if (target === texture && lastWidth == texture.width && lastHeight == texture.height) return
            target?.setRenderEffect(null)
            target = texture
            lastWidth = texture.width
            lastHeight = texture.height
            val ok = runCatching {
                val shader = RuntimeShader(SOURCE)
                shader.setFloatUniform("bounds", texture.width.toFloat(), texture.height.toFloat())
                texture.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "scene"))
            }.isSuccess
            if (!ok) texture.setRenderEffect(null)
            report(if (ok) "Effect requested · check the centre lens visually" else "Shader unavailable · original map")
        }
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> update() }
        root.addOnLayoutChangeListener(listener)
        val pending = Runnable { update() }
        root.post(pending)
        return {
            disposed = true
            root.removeCallbacks(pending)
            root.removeOnLayoutChangeListener(listener)
            target?.setRenderEffect(null)
            target = null
        }
    }
}
