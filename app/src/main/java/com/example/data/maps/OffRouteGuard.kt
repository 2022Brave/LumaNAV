package com.example.data.maps

/**
 * Requires repeated, reasonably accurate off-route observations before requesting a reroute.
 * This avoids rerouting on a single GPS jump or a temporarily poor fix.
 */
class OffRouteGuard(
    private val requiredStrikes: Int = 3,
    private val rerouteCooldownMillis: Long = 45_000L,
    private val maxTrustedAccuracyMeters: Float = 100f,
    private val minimumOffRouteMeters: Double = 75.0,
    private val accuracyMultiplier: Double = 2.0
) {
    private var strikes = 0
    private var lastRerouteAtMillis = Long.MIN_VALUE
    private var lastObservationAt: Long? = null

    fun shouldReroute(
        distanceToRouteMeters: Double,
        accuracyMeters: Float?,
        nowMillis: Long,
        progressMismatch: Boolean = false
    ): Boolean {
        if (!distanceToRouteMeters.isFinite() ||
            accuracyMeters == null ||
            !accuracyMeters.isFinite() ||
            accuracyMeters < 0f ||
            accuracyMeters > maxTrustedAccuracyMeters
        ) {
            reset()
            return false
        }
        val previous = lastObservationAt
        if (previous != null && nowMillis <= previous) return false
        if (previous != null && nowMillis - previous > 10_000L) strikes = 0
        lastObservationAt = nowMillis

        val threshold = maxOf(minimumOffRouteMeters, accuracyMeters * accuracyMultiplier)
        if (distanceToRouteMeters <= threshold && !progressMismatch) {
            strikes = 0
            return false
        }

        strikes = (strikes + 1).coerceAtMost(requiredStrikes)
        if (strikes < requiredStrikes) return false
        if (lastRerouteAtMillis != Long.MIN_VALUE &&
            nowMillis - lastRerouteAtMillis < rerouteCooldownMillis
        ) return false

        strikes = 0
        lastRerouteAtMillis = nowMillis
        return true
    }

    fun reset() {
        strikes = 0
        lastObservationAt = null
    }

    fun resetForNewJourney() {
        reset()
        lastRerouteAtMillis = Long.MIN_VALUE
    }
}
