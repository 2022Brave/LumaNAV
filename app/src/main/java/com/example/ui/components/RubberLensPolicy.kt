package com.example.ui.components

import kotlin.math.abs

/** Coordinates are cell indices. Limit stretching to a fraction of a cell, even when jumping
 * across the dock. A single selected tab remains authoritative; this is decorative only. */
internal data class RubberLensBounds(val start: Float, val end: Float)
internal object RubberLensPolicy {
    fun bounds(lead: Float, trail: Float, selected: Int, count: Int): RubberLensBounds {
        val last = (count - 1).coerceAtLeast(0).toFloat()
        val fallback = selected.toFloat().coerceIn(0f, last)
        val front = lead.takeIf { it.isFinite() }?.coerceIn(0f, last) ?: fallback
        val back = trail.takeIf { it.isFinite() }?.coerceIn(0f, last) ?: fallback
        val lag = (back - front).coerceIn(-0.62f, 0.62f)
        val trailing = (front + lag).coerceIn(0f, last)
        return RubberLensBounds(minOf(front, trailing), maxOf(front, trailing))
    }
}
