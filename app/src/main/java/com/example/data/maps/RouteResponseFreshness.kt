package com.example.data.maps

/** A delayed response from an obsolete origin must not replace a retained route.
 * Only strong live evidence can reject it; weak GPS is not a route failure. */
internal object RouteResponseFreshness {
    fun reject(displacementMeters: Double, crossTrackMeters: Double?, accuracy: Float?): Boolean =
        displacementMeters.isFinite() && displacementMeters >= 150.0 &&
            accuracy != null && accuracy.isFinite() && accuracy in 0f..25f &&
            crossTrackMeters != null && crossTrackMeters.isFinite() &&
            crossTrackMeters > maxOf(90.0, accuracy.toDouble()*3.0)

    /**
     * Provider start instructions are only current if the vehicle is still near
     * the requested origin and route. Otherwise wait for accepted GPS progress.
     */
    fun canUseStartGuidance(trusted: Boolean, displacementMeters: Double?,
        crossTrackMeters: Double?, accuracy: Float?): Boolean =
        trusted && accuracy != null && accuracy.isFinite() && accuracy in 0f..20f &&
            displacementMeters != null && displacementMeters.isFinite() && displacementMeters in 0.0..20.0 &&
            crossTrackMeters != null && crossTrackMeters.isFinite() &&
            crossTrackMeters in 0.0..maxOf(10.0, accuracy.toDouble())
}
