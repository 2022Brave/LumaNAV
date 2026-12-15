package com.example.data.maps
import kotlin.math.abs

internal object RoadLimitPolicy {
    data class Span(val begin: Int, val end: Int, val limit: Any?)
    fun sameShape(a: List<Pair<Double, Double>>, b: List<Pair<Double, Double>>): Boolean =
        a.size >= 2 && a.size == b.size && a.indices.all {
            abs(a[it].first - b[it].first) <= 0.000002 && abs(a[it].second - b[it].second) <= 0.000002
        }
    fun segmentLimits(vertices: Int, spans: List<Span>): List<Int?>? {
        if (vertices !in 2..400) return null
        val limits = arrayOfNulls<Int>(vertices - 1)
        val seen = BooleanArray(vertices - 1)
        for (span in spans) {
            if (span.begin < 0 || span.end >= vertices || span.begin >= span.end) return null
            val n = (span.limit as? Number)?.toDouble()
            val limit = n?.takeIf { it.isFinite() && it in 5.0..200.0 && it == it.toInt().toDouble() }?.toInt()
            for (i in span.begin until span.end) {
                if (seen[i]) return null
                seen[i] = true
                limits[i] = limit
            }
        }
        return limits.toList().takeIf { it.any { value -> value != null } }
    }
    fun current(limits: List<Int?>?, match: RouteMatch, accuracy: Float?, arrived: Boolean, turnMeters: Double?): Int? {
        if (arrived || accuracy == null || !accuracy.isFinite() || accuracy !in 0f..10f ||
            !match.distanceToRouteMeters.isFinite() || match.distanceToRouteMeters !in 0.0..8.0 ||
            (turnMeters != null && turnMeters <= 50.0)) return null
        val i = match.segmentIndex
        val values = limits ?: return null
        val current = values.getOrNull(i) ?: return null
        if (i > 0 && values.getOrNull(i - 1) != current) return null
        if (i < values.lastIndex && values.getOrNull(i + 1) != current) return null
        return current
    }
}
