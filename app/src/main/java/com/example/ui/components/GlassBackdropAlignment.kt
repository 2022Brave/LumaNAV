package com.example.ui.components

/** Pixel geometry for the same center-cropped artwork used by the full Music scene. */
internal data class GlassBackdropAlignment(val width: Float, val height: Float, val offsetX: Float, val offsetY: Float) {
    internal data class Transform(val scale: Float, val x: Float, val y: Float)
    fun transform(bitmapWidth: Int, bitmapHeight: Int): Transform? {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || width <= 0 || height <= 0 ||
            !width.isFinite() || !height.isFinite() || !offsetX.isFinite() || !offsetY.isFinite()) return null
        val scale = maxOf(width / bitmapWidth, height / bitmapHeight)
        if (!scale.isFinite() || scale <= 0f) return null
        return Transform(scale, (width-bitmapWidth*scale)/2f-offsetX, (height-bitmapHeight*scale)/2f-offsetY)
    }
}
