package com.example.ui.components
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

/** Screen-space sprite allocated per style load, not per GPS tick. */
internal fun createVehicleMarker(compact: Boolean, context: android.content.Context? = null): Bitmap {
    if (!compact && context != null) BlenderVehicleMarker.load(context)?.let { return it }
    val width = if (compact) 44 else 64
    val height = if (compact) 52 else 76
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        density = android.util.DisplayMetrics.DENSITY_DEFAULT
    }
    val canvas = Canvas(bitmap).apply { scale(width / 44f, height / 52f) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val cyan = Color.rgb(0, 217, 245)
    if (compact) {
        val arrow = Path().apply {
            moveTo(22f, 8f); lineTo(34f, 38f); lineTo(22f, 32f); lineTo(10f, 38f); close()
        }
        paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f
        canvas.drawPath(arrow, paint)
        paint.style = Paint.Style.FILL; paint.color = cyan
        canvas.drawPath(arrow, paint)
        return bitmap
    }
    paint.color = Color.argb(100, 0, 0, 0)
    canvas.drawRoundRect(RectF(6f, 7f, 39f, 49f), 12f, 12f, paint)
    paint.color = cyan; paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f
    canvas.drawRoundRect(RectF(7f, 3f, 37f, 47f), 11f, 11f, paint)
    paint.style = Paint.Style.FILL
    paint.shader = LinearGradient(8f, 5f, 36f, 44f,
        intArrayOf(Color.WHITE, Color.rgb(189, 209, 216), Color.rgb(70, 90, 101)),
        floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP)
    canvas.drawRoundRect(RectF(9f, 5f, 35f, 45f), 9f, 9f, paint)
    paint.shader = null
    paint.color = Color.rgb(22, 42, 51)
    canvas.drawRoundRect(RectF(12f, 13f, 32f, 23f), 4f, 4f, paint)
    canvas.drawRoundRect(RectF(12f, 28f, 32f, 38f), 4f, 4f, paint)
    paint.color = Color.WHITE
    canvas.drawRoundRect(RectF(12f, 7f, 18f, 10f), 1.5f, 1.5f, paint)
    canvas.drawRoundRect(RectF(26f, 7f, 32f, 10f), 1.5f, 1.5f, paint)
    paint.color = Color.rgb(237, 60, 65)
    canvas.drawRoundRect(RectF(12f, 41f, 18f, 43f), 1f, 1f, paint)
    canvas.drawRoundRect(RectF(26f, 41f, 32f, 43f), 1f, 1f, paint)
    return bitmap
}
