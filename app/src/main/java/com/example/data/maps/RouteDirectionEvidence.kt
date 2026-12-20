package com.example.data.maps

/** Heading divergence is useful only on an interior segment, away from a junction.
 * It does not identify the actual level of vertically overlapping roads. */
internal object RouteDirectionEvidence {
    fun contradicts(match: RouteMatch, accuracy: Float?, speedKmh: Int?,
        turnMeters: Double?): Boolean =
        !match.ambiguousProgress && accuracy != null && accuracy in 0f..10f &&
            speedKmh != null && speedKmh in 20..300 &&
            match.distanceToRouteMeters in 0.0..25.0 &&
            (match.headingErrorDegrees ?: -1.0) in 135.0..180.0 &&
            maxOf(match.distanceFromSegmentEndMeters ?: -1.0,
                match.straightCorridorClearanceMeters ?: -1.0) >= 18.0 &&
            turnMeters != null && turnMeters.isFinite() && turnMeters > 50.0
}
