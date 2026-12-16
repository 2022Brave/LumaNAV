package com.example.ui.components

/** Provider layer IDs, not guessed road geometry. Unknown layers stay hidden in projection. */
internal object RoadDisplayPolicy {
    data class Road(val color: String, val width: Float, val opacity: Float)
    fun wireframe(layerId: String, ambient: Boolean): Road? {
        val id = layerId.lowercase()
        if (!id.startsWith("highway_") && !id.startsWith("road_") &&
            !id.startsWith("bridge_") && !id.startsWith("tunnel_")) return null
        if (listOf("pier", "path", "pedestrian", "cycle", "rail", "transit", "oneway",
                "casing", "outline", "name", "label", "ref", "shield").any { id.contains(it) }) return null
        val major = listOf("motorway", "trunk", "major", "primary", "secondary").any { id.contains(it) }
        val tunnel = id.startsWith("tunnel_")
        return when {
            id.endsWith("_subtle") -> Road("#357783", if (ambient) 1.2f else 1.8f, .78f)
            tunnel -> Road("#357783", if (ambient) 1.3f else 1.7f, .65f)
            major -> Road(if (ambient) "#00A5B7" else "#00D9F5", if (ambient) 2.3f else 3.4f, .95f)
            else -> Road(if (ambient) "#245C65" else "#287F8A", if (ambient) 1.1f else 1.7f, .82f)
        }
    }
}
