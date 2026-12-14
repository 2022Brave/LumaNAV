package com.example.ui.components

/** Pace camera updates to observed delivery cadence, without inventing locations.
 * Native interpolation is bounded; stale or irregular updates never start a long animation. */
internal class CameraPacingPolicy {
    private var lastTargetAt: Long? = null
    fun reset() { lastTargetAt = null }
    fun duration(now: Long, moving: Boolean): Int {
        val previous = lastTargetAt
        lastTargetAt = now
        if (!moving) return 320
        val gap = previous?.let { now - it }
        return if (gap == null || gap !in 200L..2000L) 900
            else (gap * 0.92).toInt().coerceIn(200, 1100)
    }
}
