package com.example.data.trip

/** Stop evidence uses distinct monotonic GPS timestamps, never wall-clock or missing samples. */
internal class TripStopPolicy {
    private var firstStop: Long? = null
    private var lastStop: Long? = null

    fun reset() {
        firstStop = null
        lastStop = null
    }

    fun update(stopped: Boolean, fixElapsed: Long): Boolean {
        if (!stopped || fixElapsed < 0L) {
            reset()
            return false
        }
        val previous = lastStop
        if (previous != null && fixElapsed <= previous) return false
        if (previous != null && fixElapsed - previous > MAX_FIX_GAP_MS) reset()
        lastStop = fixElapsed
        val first = firstStop ?: fixElapsed.also { firstStop = it }
        return fixElapsed - first >= STOP_DURATION_MS
    }

    companion object {
        const val MAX_FIX_GAP_MS = 15_000L
        private const val STOP_DURATION_MS = 90_000L
    }
}
