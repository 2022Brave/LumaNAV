package com.example.data.maps

/** Translate provider-supplied shape indices to the same distance domain used by
 * NavigationProgressTracker. Missing or invalid indices retain the provider length. */
internal object ManeuverAnchorPolicy {
    fun coordinateDistance(geometry: PreparedRoute, latitude: Double?, longitude: Double?,
        routeMeters: Double, fallback: Double): Double {
        if (!routeMeters.isFinite() || routeMeters <= 0.0 || latitude == null || longitude == null ||
            !latitude.isFinite() || !longitude.isFinite() || !fallback.isFinite()) return fallback
        val expected = (fallback / routeMeters).coerceIn(0.0, 1.0)
        val tolerance = 100.0 / routeMeters
        val window = (expected - tolerance).coerceAtLeast(0.0)..(expected + tolerance).coerceAtMost(1.0)
        val match = geometry.match(latitude, longitude, expected, window) ?: return fallback
        return if (match.distanceToRouteMeters <= 20.0 && match.progressFraction in window)
            match.progressFraction * routeMeters else fallback
    }

    fun distance(geometry: PreparedRoute, vertex: Int, routeMeters: Double, fallback: Double): Double {
        val along = geometry.distanceAtVertex(vertex)
        if (along != null && routeMeters.isFinite() && routeMeters > 0.0 && geometry.lengthMeters > 0.0)
            return (along / geometry.lengthMeters * routeMeters).coerceIn(0.0, routeMeters)
        return fallback.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    }
}
