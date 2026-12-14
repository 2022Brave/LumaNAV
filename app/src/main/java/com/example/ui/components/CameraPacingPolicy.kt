package com.example.ui.components

/** Pace camera updates to observed delivery cadence, without inventing locations.
 * Native interpolation is bounded; stale or irregular updates never start a long animation. */
internal class CameraPacingPolicy {
    private var lastTargetAt: Long? = null
    private var wasMoving = false
    fun reset() { lastTargetAt = null; wasMoving = false }
    fun duration(now: Long, moving: Boolean): Int {
        val previous = lastTargetAt
        val continuous = wasMoving
        lastTargetAt = now
        wasMoving = moving
        if (!moving) return 320
        val gap = previous?.let { now - it }
        if (gap == null || !continuous) return 600
        if (gap !in 200L..2000L) return if (gap > 2000L) 320 else 180
        return (gap * 0.92).toInt().coerceIn(180, 1100)
    }
}
