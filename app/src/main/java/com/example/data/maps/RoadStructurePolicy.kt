package com.example.data.maps

/** Route structures are attributed by the router, never inferred from GPS altitude.
 * An ordinary bridge is not automatically a flyover. Missing edge attributes are unknown. */
internal object RoadStructurePolicy {
    data class Edge(val begin: Int, val end: Int, val bridge: Any?, val use: Any?, val tunnel: Any? = null)
    data class Segment(val bridge: Boolean?, val ramp: Boolean?, val tunnel: Boolean? = null)
    data class Attributes(val limits: List<Int?>?, val structures: List<Segment?>?)
    fun segments(vertices: Int, edges: List<Edge>): List<Segment?>? {
        if (vertices !in 2..400) return null
        val result = arrayOfNulls<Segment>(vertices - 1)
        val seen = BooleanArray(vertices - 1)
        for (edge in edges) {
            if (edge.begin < 0 || edge.end >= vertices || edge.begin >= edge.end) return null
            val bridge = edge.bridge as? Boolean
            val ramp = (edge.use as? String)?.let { when (it) { "ramp" -> true; "road", "turn_channel" -> false; else -> null } }
            val tunnel = edge.tunnel as? Boolean
            for (i in edge.begin until edge.end) {
                if (seen[i]) return null
                seen[i] = true
                if (bridge != null || ramp != null || tunnel != null) result[i] = Segment(bridge, ramp, tunnel)
            }
        }
        return result.toList().takeIf { it.any { segment -> segment != null } }
    }

    /** Describe contiguous mapped ramp/bridge transitions on the selected
     * route, not an unselected competing road or an inferred road level.
     * Keep the original maneuver and omit uncertain evidence. */
    fun hint(window: RoadLimitPolicy.Window, values: List<Segment?>, route: PreparedRoute,
        match: RouteMatch, accuracy: Float?, turnMeters: Double?): String? {
        if (match.ambiguousProgress || accuracy == null || accuracy !in 0f..10f ||
            match.distanceToRouteMeters !in 0.0..8.0 ||
            match.progressFraction !in 0.0..1.0 ||
            turnMeters == null || turnMeters !in 0.0..250.0 ||
            values.size != window.lastVertex - window.firstVertex ||
            !window.contains(match.segmentIndex)) return null
        val position = match.progressFraction * route.lengthMeters
        val turn = position + turnMeters
        var rampSeen = false
        var bridgeSeen = false
        for (i in match.segmentIndex until window.lastVertex) {
            val start = route.distanceAtVertex(i) ?: return null
            val end = route.distanceAtVertex(i + 1) ?: return null
            if (start > turn + 160.0) break
            if (end < turn - 25.0) continue
            val segment = values[i - window.firstVertex] ?: return null
            if (segment.tunnel == true) return null
            // Require a contiguous ramp-to-bridge transition. An unrelated
            // bridge farther along the route is not corroborating evidence.
            // A ramp belonging to a later junction must not describe this turn.
            val entersRamp = segment.ramp == true && start <= turn + 35.0 && end >= turn - 25.0
            if ((rampSeen || entersRamp) && segment.bridge == true)
                return "Ramp leads onto mapped bridge"
            // Explicitly leaving a bridge for an attributed non-bridge ramp
            // near this maneuver is useful at stacked-road junctions. A
            // missing bridge flag must not be interpreted as surface-level.
            if (bridgeSeen && segment.ramp == true && segment.bridge == false &&
                start in (turn - 25.0)..(turn + 60.0))
                return "Exit mapped bridge via ramp"
            rampSeen = entersRamp || (rampSeen && segment.ramp == true)
            bridgeSeen = segment.bridge == true
        }
        return null
    }
}
