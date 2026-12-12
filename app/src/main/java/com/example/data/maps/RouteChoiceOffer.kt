package com.example.data.maps

internal data class RouteChoiceOffer(val origin: Pair<Double, Double>, val requestedAt: Long,
    val preferences: RoutingPreferences, val routes: Map<String, LiveDrivingRoute>) {
    fun canSelect(current: Pair<Double, Double>, now: Long, currentPreferences: RoutingPreferences): Boolean =
        currentPreferences == preferences && now - requestedAt in 0L..120_000L &&
        DestinationSearchRepository.distanceMeters(origin.first, origin.second, current.first, current.second) <= 50.0
}

internal object StopCorridor {
    /** Rank by along-route position and geometric distance, not estimated driving detour. */
    fun rank(route: PreparedRoute, progress: Double, lat: Double, lon: Double): Double? {
        val match = route.match(lat, lon) ?: return null
        val ahead = (match.progressFraction - progress.coerceIn(0.0, 1.0)) * route.lengthMeters
        if (ahead !in -50.0..10_000.0 || match.distanceToRouteMeters > 1500.0) return null
        return ahead.coerceAtLeast(0.0) + match.distanceToRouteMeters
    }
}
