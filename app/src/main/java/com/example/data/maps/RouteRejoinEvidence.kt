package com.example.data.maps

/** Cancel only a queued retry when distinct fresh fixes prove that the retained route
 * is usable again. Never cancel an in-flight provider request or a user route choice. */
internal class RouteRejoinEvidence {
    private var first: Long? = null
    fun observe(confirmed: Boolean, now: Long): Boolean {
        if (!confirmed || now < 0) { reset(); return false }
        val previous = first
        if (previous == null || now < previous || now - previous > 5000L) {
            first = now
            return false
        }
        if (now - previous < 1000L) return false
        reset()
        return true
    }
    fun reset() { first = null }

    companion object {
        /** Passing close to the old route is insufficient on parallel or stacked roads.
         * A moving, course-aligned, accurate match is necessary to cancel a queued retry.
         * This does not claim to identify road level or lane.
         */
        fun hasDirectionalMatch(match: RouteMatch, accuracy: Float?, reliableSpeedKmh: Int?): Boolean =
            !match.ambiguousProgress && accuracy != null && accuracy.isFinite() && accuracy in 0f..15f &&
                reliableSpeedKmh != null && reliableSpeedKmh in 12..300 &&
                match.distanceToRouteMeters.isFinite() &&
                match.distanceToRouteMeters in 0.0..maxOf(12.0, accuracy.toDouble()) &&
                match.headingErrorDegrees?.let { it.isFinite() && it in 0.0..60.0 } == true
    }
}
