package com.example.data.maps

/** Retry failed requests at 15, 30, 60, 120 seconds max. */
internal class RouteRetryPolicy {
    private var failures = 0
    private var nextAllowedAt: Long? = null
    private var lastStartedAt: Long? = null

    /**
     * A real offline-to-online transition may shorten provider backoff, but
     * the expedited reconnect path cannot issue requests faster than every 15 seconds.
     * Ordinary provider failures retain exponential backoff.
     */
    fun tryStart(now: Long, reconnected: Boolean = false): Boolean {
        if (now < 0L) return false
        val mayRecover = reconnected && (lastStartedAt?.let { now >= it && now - it >= 15_000L } ?: true)
        if (nextAllowedAt?.let { now < it } == true && !mayRecover) return false
        lastStartedAt = now
        nextAllowedAt = now + 15_000L
        return true
    }
    fun failed(now: Long) {
        failures = (failures + 1).coerceAtMost(4)
        nextAllowedAt = now + (15_000L shl (failures - 1)).coerceAtMost(120_000L)
    }
    fun succeeded(now: Long) {
        failures = 0
        // A confirmed wrong turn can occur immediately after departure.
        // Failed calls still use the full exponential backoff.
        nextAllowedAt = now + 4_000L
    }
    fun reset() { failures = 0; nextAllowedAt = null; lastStartedAt = null }
}
