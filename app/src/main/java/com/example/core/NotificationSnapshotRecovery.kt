package com.example.core

/** A first binder read failure gets a short grace period. If that retry
 * also fails, cached-only guidance/actions are no longer authoritative.
 * Continue a single low-frequency recovery attempt even without new events. */
internal class NotificationSnapshotRecovery {
    data class Decision(val discardUnconfirmed: Boolean, val retryDelayMs: Long?)

    private var degraded = false

    fun onRead(succeeded: Boolean, retry: Boolean): Decision {
        if (succeeded) {
            reset()
            return Decision(false, null)
        }
        if (retry) degraded = true
        return Decision(degraded, if (degraded) 15_000L else 750L)
    }

    fun reset() { degraded = false }
}
