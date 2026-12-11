package com.example.data.maps

/** Retry failed requests at 15, 30, 60, 120 seconds max. */
internal class RouteRetryPolicy {
    private var failures = 0
    private var nextAllowedAt: Long? = null
    fun tryStart(now: Long): Boolean {
        if (nextAllowedAt?.let { now < it } == true) return false
        nextAllowedAt = now + 15_000L
        return true
    }
    fun failed(now: Long) {
        failures = (failures + 1).coerceAtMost(4)
        nextAllowedAt = now + (15_000L shl (failures - 1)).coerceAtMost(120_000L)
    }
    fun succeeded(now: Long) {
        failures = 0
        nextAllowedAt = now + 15_000L
    }
    fun reset() { failures = 0; nextAllowedAt = null }
}
