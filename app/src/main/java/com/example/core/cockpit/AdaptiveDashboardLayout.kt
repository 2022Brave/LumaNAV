package com.example.core.cockpit

/** Classify the available app window, including split screen, in density-independent pixels. */
internal object AdaptiveDashboardLayout {
    fun isExpanded(widthDp: Float, heightDp: Float): Boolean {
        if (!widthDp.isFinite() || !heightDp.isFinite()) return false
        return minOf(widthDp, heightDp) >= 600f && maxOf(widthDp, heightDp) >= 840f
    }
}
