package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/** Controlled live backdrop with no capture, readback or network map. Drag the actual
 * drawn source under the fixed AGSL lens; foreground labels remain separate. */
@Composable
internal fun LiveGlassSourcePreview(enabled: Boolean, modifier: Modifier = Modifier, onStatus: (String) -> Unit) {
    if (Build.VERSION.SDK_INT >= 33) {
        AndroidView(factory = { context -> GlassSceneView(context) }, modifier = modifier,
            update = { it.report = onStatus; it.setLensEnabled(enabled) })
    }
}

@RequiresApi(33)
private class GlassSceneView(context: Context) : View(context) {
    var report: (String) -> Unit = {}
    private var lens = false
    private var applied = false
    private var configuredWidth = 0
    private var configuredHeight = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dx = 0f
    private var dy = 0f
    private var lastX = 0f
    private var lastY = 0f
    init { contentDescription = "Live glass optics test. Drag the backdrop to observe refraction." }
    fun setLensEnabled(enabled: Boolean) {
        if (lens == enabled && configuredWidth == width && configuredHeight == height) return
        lens = enabled
        configure()
    }
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) { super.onSizeChanged(w,h,oldw,oldh); configure() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); configure() }
    override fun onDetachedFromWindow() { setRenderEffect(null); applied = false; super.onDetachedFromWindow() }
    private fun configure() {
        if (width <= 0 || height <= 0) return
        configuredWidth = width; configuredHeight = height
        applied = lens && isHardwareAccelerated && runCatching {
            setRenderEffect(ExperimentalMapRefraction.createLens(width,height,resources.displayMetrics.density))
        }.isSuccess
        if (!applied) setRenderEffect(null)
        post { report(if (applied) "GPU lens active on live source · drag to verify" else if (lens) "Lens unavailable · original source" else "Original source · lens off") }
    }
    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.rgb(7,16,23))
        val step = (resources.displayMetrics.density * 28f).coerceAtLeast(18f)
        paint.strokeWidth = 1.5f * resources.displayMetrics.density
        paint.color = Color.rgb(35,68,77)
        var x = dx % step - step
        while (x < width) { canvas.drawLine(x,0f,x,height.toFloat(),paint); x += step }
        var y = dy % step - step
        while (y < height) { canvas.drawLine(0f,y,width.toFloat(),y,paint); y += step }
        val stride = step * 4f
        paint.strokeWidth = 3f * resources.displayMetrics.density
        paint.color = Color.rgb(0,217,245)
        var r = (dx+dy) % stride - stride
        while (r < width + height) { canvas.drawLine(r,0f,r-height,height.toFloat(),paint); r += stride }
        paint.color = Color.rgb(213,229,231)
        paint.textSize = 13f * resources.displayMetrics.scaledDensity
        var label = dx % (step*5) - step*5
        while (label < width) {
            canvas.drawText("LUMA", label, height*.55f+(dy % step),paint)
            label += step*5
        }
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); lastX=event.x; lastY=event.y; return true }
            MotionEvent.ACTION_MOVE -> { dx=(dx+event.x-lastX)%10000f; dy=(dy+event.y-lastY)%10000f; lastX=event.x; lastY=event.y; invalidate(); return true }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { parent?.requestDisallowInterceptTouchEvent(false); if (event.actionMasked==MotionEvent.ACTION_UP) performClick(); return true }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}
