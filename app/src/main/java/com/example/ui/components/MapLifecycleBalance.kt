package com.example.ui.components

/** Balances native view callbacks even when Compose removes a foreground map. Main thread only. */
internal class MapLifecycleBalance(
    private val onStart: () -> Unit,
    private val onResume: () -> Unit,
    private val onPause: () -> Unit,
    private val onStop: () -> Unit,
    private val onDestroy: () -> Unit
) {
    private var started = false
    private var resumed = false
    val isResumed: Boolean get() = resumed && !isDestroyed
    var isDestroyed = false
        private set

    fun start() {
        if (isDestroyed || started) return
        onStart()
        started = true
    }

    fun resume() {
        if (isDestroyed || resumed) return
        start()
        onResume()
        resumed = true
    }

    fun pause() {
        if (!resumed) return
        resumed = false
        onPause()
    }

    fun stop() {
        pause()
        if (!started) return
        started = false
        onStop()
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        stop()
        onDestroy()
    }
}

/** Prevent callbacks from superseded style loads from replacing current map state. */
internal class MapStyleRequestGate {
    private var generation = 0L
    fun begin(): Long = ++generation
    fun invalidate() { generation++ }
    fun isCurrent(request: Long): Boolean = request == generation
}
