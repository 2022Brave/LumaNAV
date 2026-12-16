package com.example.ui.components

/** Fit numerals to the inscribed clear region of the arc, not the outer panel. */
internal object ProjectionGaugeFit {
    fun maximumFont(width: Float,height: Float,arc: Boolean,extraLine: Boolean): Float {
        if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f) return 12f
        if (!arc) return minOf(width*.96f/1.8f,height*(if (extraLine) .56f else .73f),200f)
        val diameter=minOf(width,height)
        val stroke=(diameter*.032f).coerceIn(4.5f,10f)
        val clearDiameter=(diameter-8.6f*stroke).coerceAtLeast(12f)
        return minOf(clearDiameter*.88f/2.05f,
            clearDiameter*(if (extraLine) .42f else .58f),200f).coerceAtLeast(12f)
    }
}
