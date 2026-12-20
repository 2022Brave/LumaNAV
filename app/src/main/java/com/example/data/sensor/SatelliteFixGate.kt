package com.example.data.sensor

internal enum class SatelliteTransition { NONE, DISABLED, REENABLED }

/** A provider toggle creates a new GNSS acquisition epoch. Queued callbacks
 * from before the toggle and obsolete one-shot requests cannot revive live GPS. */
internal class SatelliteFixGate {
    private var enabled: Boolean? = null
    private var generation = 0L
    private var earliestFix = 0L

    fun update(available: Boolean?, now: Long): SatelliteTransition {
        if (available == null || available == enabled || now < 0L) return SatelliteTransition.NONE
        val wasEnabled = enabled
        enabled = available
        if (!available || wasEnabled == false) {
            generation++
            earliestFix = maxOf(earliestFix, now)
            return if (available) SatelliteTransition.REENABLED else SatelliteTransition.DISABLED
        }
        return SatelliteTransition.NONE
    }

    fun requestEpoch(): Long = generation

    fun accepts(fixElapsed: Long, requestEpoch: Long? = null): Boolean =
        enabled != false && fixElapsed >= earliestFix &&
            (requestEpoch == null || requestEpoch == generation)
}
