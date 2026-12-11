package com.example.ui.components

/** Bounded edge width in physical pixels: never let the rim swallow the lens face. */
internal fun glassBevel(width: Float, height: Float, radius: Float): Float {
    if (!width.isFinite() || !height.isFinite() || !radius.isFinite() || width <= 0f || height <= 0f) return 1f
    val shortSide = minOf(width, height)
    return minOf(radius.coerceAtLeast(0f) * 0.48f + 2f, shortSide * 0.24f, 24f).coerceAtLeast(0.25f)
}
