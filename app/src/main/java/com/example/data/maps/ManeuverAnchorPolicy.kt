package com.example.data.maps

/** Translate provider-supplied shape indices to the same distance domain used by
 * NavigationProgressTracker. Missing or invalid indices retain the provider length. */
internal object ManeuverAnchorPolicy {
    fun distance(geometry: PreparedRoute, vertex: Int, routeMeters: Double, fallback: Double): Double {
        val along = geometry.distanceAtVertex(vertex)
        if (along != null && routeMeters.isFinite() && routeMeters > 0.0 && geometry.lengthMeters > 0.0)
            return (along / geometry.lengthMeters * routeMeters).coerceIn(0.0, routeMeters)
        return fallback.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    }
}
