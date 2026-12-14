package com.example.ui.components

/** Bounded edge width in physical pixels: never let the rim swallow the lens face. */
internal fun glassBevel(width: Float, height: Float, radius: Float): Float {
    if (!width.isFinite() || !height.isFinite() || !radius.isFinite() || width <= 0f || height <= 0f) return 1f
    val shortSide = minOf(width, height)
    return minOf(radius.coerceAtLeast(0f) * 0.48f + 2f, shortSide * 0.24f, 24f).coerceAtLeast(0.25f)
}

/** Stronger curved-edge sampling, bounded to a small fraction of the surface. */
internal data class ArtworkOptics(val bendPx: Float, val chromaPx: Float)
internal fun artworkOptics(width: Float, height: Float, radius: Float): ArtworkOptics {
    val bevel = glassBevel(width, height, radius)
    return ArtworkOptics(minOf(14f, bevel * 0.78f), minOf(1.6f, bevel * 0.10f))
}
internal fun artworkLensAllowed(width: Float, height: Float): Boolean =
    width.isFinite() && height.isFinite() && minOf(width, height) >= 32f &&
        width.toDouble() * height.toDouble() <= 1_250_000.0

internal fun opticalLensAllowed(width: Float, height: Float): Boolean =
    width.isFinite() && height.isFinite() && minOf(width, height) >= 16f &&
        width.toDouble() * height.toDouble() <= 1_250_000.0
