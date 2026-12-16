package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path

/** Every mode uses a directional arrow; never a car silhouette. */
internal fun createVehicleMarker(compact: Boolean, context: android.content.Context? = null): Bitmap {
    if (!compact && context != null) BlenderArrowMarker.load(context)?.let { return it }
    val width=if (compact) 44 else 64
    val height=if (compact) 52 else 72
    val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply {
        density=android.util.DisplayMetrics.DENSITY_DEFAULT
    }
    val canvas=Canvas(bitmap).apply { scale(width/44f,height/52f) }
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin=Paint.Join.ROUND }
    val arrow=Path().apply {
        moveTo(22f,5f); lineTo(6f,42f); lineTo(22f,34f); lineTo(38f,42f); close()
    }
    paint.color=Color.rgb(5,22,29); paint.style=Paint.Style.STROKE; paint.strokeWidth=4f
    canvas.drawPath(arrow,paint)
    paint.color=Color.rgb(191,247,255); paint.strokeWidth=2f
    canvas.drawPath(arrow,paint)
    paint.style=Paint.Style.FILL; paint.color=Color.rgb(0,217,245)
    canvas.drawPath(arrow,paint)
    return bitmap
}
