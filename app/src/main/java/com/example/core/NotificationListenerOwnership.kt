package com.example.core

/** Main-thread listener callbacks can outlive a replaced service instance. */
internal class NotificationListenerOwnership<T : Any> {
    private var current: T? = null
    fun attach(owner: T) { current = owner }
    fun isCurrent(owner: T): Boolean = current === owner
    fun detach(owner: T): Boolean {
        if (!isCurrent(owner)) return false
        current = null
        return true
    }
}

/** Throttle rebind requests from the foreground and periodic media tick. */
internal class NotificationReconnectPolicy(private val intervalMs: Long = 30_000L) {
    private var lastRequestMs: Long? = null
    @Synchronized
    fun shouldRequest(accessGranted: Boolean, connected: Boolean, nowMs: Long): Boolean {
        if (!accessGranted || connected) {
            lastRequestMs = null
            return false
        }
        val last = lastRequestMs
        if (last != null && nowMs >= last && nowMs - last < intervalMs) return false
        lastRequestMs = nowMs
        return true
    }
}
