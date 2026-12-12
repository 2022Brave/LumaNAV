package com.example.data.maps

enum class RouteAvoidance(val label: String, val roadLabel: String, val costingKey: String) {
    TOLLS("Avoid tolls", "toll roads", "use_tolls"),
    HIGHWAYS("Avoid highways", "highways", "use_highways"),
    FERRIES("Avoid ferries", "ferries", "use_ferry")
}

data class RoutingPreferences(
    val avoidTolls: Boolean = false,
    val avoidHighways: Boolean = false,
    val avoidFerries: Boolean = false
) {
    fun enabled(option: RouteAvoidance): Boolean = when (option) {
        RouteAvoidance.TOLLS -> avoidTolls
        RouteAvoidance.HIGHWAYS -> avoidHighways
        RouteAvoidance.FERRIES -> avoidFerries
    }
    val hasAvoidance: Boolean get() = RouteAvoidance.entries.any { enabled(it) }
    fun costingOptions(): Map<String, Double> = RouteAvoidance.entries.filter { enabled(it) }
        .associate { it.costingKey to 0.0 }
}
