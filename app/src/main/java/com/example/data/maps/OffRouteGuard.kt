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
    private var mismatchEvidence: Boolean? = null
    private var firstStrikeAt: Long? = null

    fun shouldReroute(
        distanceToRouteMeters: Double,
        accuracyMeters: Float?,
        nowMillis: Long,
        progressMismatch: Boolean = false,
        positionAmbiguous: Boolean = false
    ): Boolean {
        if (!distanceToRouteMeters.isFinite() || distanceToRouteMeters < 0.0 ||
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
        if (previous != null && nowMillis - previous > 10_000L) { strikes = 0; firstStrikeAt = null }
        lastObservationAt = nowMillis

        val geometricMinimum = when {
            accuracyMeters <= 12f -> minOf(minimumOffRouteMeters, 30.0)
            accuracyMeters <= 20f -> minOf(minimumOffRouteMeters, 45.0)
            else -> minimumOffRouteMeters
        }
        val threshold = maxOf(geometricMinimum, accuracyMeters * accuracyMultiplier)
        // An ambiguous but geographically nearby route match is not proof of
        // a wrong turn. Actual sustained separation still counts.
        val confirmedMismatch = progressMismatch && !positionAmbiguous
        if (distanceToRouteMeters <= threshold && !confirmedMismatch) {
            strikes = 0
            mismatchEvidence = null
            firstStrikeAt = null
            return false
        }

        val mismatchOnly = confirmedMismatch && distanceToRouteMeters <= threshold
        if (mismatchEvidence != mismatchOnly) { strikes = 0; firstStrikeAt = null }
        if (firstStrikeAt == null) firstStrikeAt = nowMillis
        mismatchEvidence = mismatchOnly
        strikes = (strikes + 1).coerceAtMost(requiredStrikes)
        if (strikes < requiredStrikes || nowMillis - (firstStrikeAt ?: nowMillis) < 1_500L) return false
        if (lastRerouteAtMillis != Long.MIN_VALUE &&
            nowMillis - lastRerouteAtMillis < rerouteCooldownMillis
        ) return false

        strikes = 0
        firstStrikeAt = null
        lastRerouteAtMillis = nowMillis
        return true
    }

    fun reset() {
        strikes = 0
        lastObservationAt = null
        mismatchEvidence = null
        firstStrikeAt = null
    }

    fun resetForNewJourney() {
        reset()
        lastRerouteAtMillis = Long.MIN_VALUE
    }
}
