package com.example.ui.components

import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import kotlin.math.ceil

/** Public platform API added in SDK 37.2. Resolve by presence because this
 * project compiles against 36.1; no hidden API or pixel readback is used.
 * Older devices keep the existing optical rim and layered fallback. */
@RequiresApi(33)
internal object NativeBackdropGlass {
    private val setter by lazy {
        if (Build.VERSION.SDK_INT < 37) null else runCatching {
            RenderNode::class.java.getMethod("setBackdropRenderEffect", RenderEffect::class.java)
        }.getOrNull()
    }
    fun available(): Boolean = setter != null

    private const val SOURCE = """
        uniform shader backdrop;
        uniform float2 bounds;
        uniform float radius;
        uniform float displacement;
        half4 main(float2 p) {
            float2 delta = p-bounds*.5;
            float2 q = abs(delta)-max(bounds*.5-radius,float2(0.0));
            float2 outside = max(q,float2(0.0));
            float len = length(outside);
            float d = len+min(max(q.x,q.y),0.0)-radius;
            float edge = 1.0-smoothstep(0.0,max(2.0,radius*.65),max(-d,0.0));
            float feather = smoothstep(0.0,2.0,-d);
            float2 n = len>.001 ? sign(delta)*outside/len :
                (q.x>q.y ? float2(sign(delta.x),0.0) : float2(0.0,sign(delta.y)));
            float2 hi = max(bounds-float2(1.0),float2(0.0));
            float2 warped=clamp(p-n*displacement*edge*edge*feather,float2(0.0),hi);
            half4 c=backdrop.eval(warped);
            // Restrained dark optical transmission preserves foreground contrast.
            return half4(c.rgb*0.66,c.a);
        }
    """
    fun create(width: Float, height: Float, radius: Float): RenderNode? = runCatching {
        val method = setter ?: return null
        if (!width.isFinite() || !height.isFinite() || width < 2f || height < 2f ||
            width.toDouble()*height > 450_000.0) return null
        val w=ceil(width).toInt()
        val h=ceil(height).toInt()
        val r=radius.coerceIn(0f,minOf(width,height)/2f)
        val shader=RuntimeShader(SOURCE)
        shader.setFloatUniform("bounds",width,height)
        shader.setFloatUniform("radius",r)
        shader.setFloatUniform("displacement",(r*.25f).coerceIn(1f,10f))
        val effect=RenderEffect.createRuntimeShaderEffect(shader,"backdrop")
        val node=RenderNode("LumaNAV live backdrop")
        node.setPosition(0,0,w,h)
        node.setOutline(Outline().apply { setRoundRect(0,0,w,h,r) })
        node.setClipToOutline(true)
        method.invoke(node,effect)
        val recording=node.beginRecording(w,h)
        try {
            // A real, almost-transparent draw keeps the bounded node in the
            // display list; the platform supplies the already-drawn backdrop.
            recording.drawRoundRect(0f,0f,width,height,r,r,Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color=0x080B1115
            })
        } finally { node.endRecording() }
        node
    }.getOrNull()

    fun draw(canvas: Canvas,node: RenderNode): Boolean =
        canvas.isHardwareAccelerated && runCatching { canvas.drawRenderNode(node) }.isSuccess
}
