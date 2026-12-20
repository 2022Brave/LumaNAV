package com.example.car

/** Owns one visible host callback at a time. A failed binder registration can
 * retry while visible, but callbacks queued by a failed or stopped session
 * cannot create displays or change the active map. Main thread only. */
internal class HostSurfaceRegistration {
    private var visible = false
    private var epoch = 0L
    private var current: Long? = null
    private var lastAttempt: Long? = null

    val registered: Boolean get() = visible && current != null

    fun start() {
        if (!visible) {
            visible = true
            lastAttempt = null
        }
    }

    fun begin(now: Long): Long? {
        if (!visible || current != null || now < 0L) return null
        val previous = lastAttempt
        if (previous != null && (now < previous || now - previous < 5_000L)) return null
        lastAttempt = now
        return (++epoch).also { current = it }
    }

    fun accepts(ticket: Long): Boolean = visible && current == ticket

    fun failed(ticket: Long) {
        if (accepts(ticket)) current = null
    }

    /** Return whether the visible owner must detach, even after a failed attempt. */
    fun stop(): Boolean {
        val detach = visible
        visible = false
        current = null
        lastAttempt = null
        return detach
    }
}
