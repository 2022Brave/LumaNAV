package com.example.data.maps
import kotlin.math.abs

internal object RoadLimitPolicy {
    data class Span(val begin: Int, val end: Int, val limit: Any?)
    data class Window(val firstVertex: Int, val lastVertex: Int) {
        fun contains(segment: Int) = segment >= firstVertex && segment < lastVertex
        fun coversAhead(segment: Int, finalVertex: Int = -1) = contains(segment) &&
            (lastVertex == finalVertex || lastVertex - segment > 12)
    }
    data class Coverage(val window: Window, val limits: List<Int?>) {
        fun current(match: RouteMatch, accuracy: Float?, arrived: Boolean, turnMeters: Double?): Int? {
            val local = match.segmentIndex - window.firstVertex
            // Window endpoints are not evidence about adjacent road segments.
            if (local <= 0 || local >= limits.lastIndex) return null
            return RoadLimitPolicy.current(limits, match.copy(segmentIndex = local), accuracy, arrived, turnMeters)
        }
    }
    /** Contiguous original geometry; no resampling or fabricated connecting segments. */
    fun window(geometry: PreparedRoute, vertexCount: Int, segment: Int): Window? {
        if (vertexCount < 2 || segment !in 0 until vertexCount - 1) return null
        val first = (segment - 8).coerceAtLeast(0)
        val start = geometry.distanceAtVertex(first) ?: return null
        var end = first
        for (i in first + 1..minOf(vertexCount - 1, first + 399)) {
            val distance = geometry.distanceAtVertex(i) ?: break
            if (distance - start > 25_000.0) break
            end = i
        }
        return Window(first, end).takeIf { it.contains(segment) }
    }
    fun sameShape(a: List<Pair<Double, Double>>, b: List<Pair<Double, Double>>): Boolean =
        a.size >= 2 && a.size == b.size && a.indices.all {
            a[it].first in -90.0..90.0 && b[it].first in -90.0..90.0 &&
                a[it].second in -180.0..180.0 && b[it].second in -180.0..180.0 &&
                abs(a[it].first - b[it].first) <= 0.000002 && abs(a[it].second - b[it].second) <= 0.000002
        }

    /** Permit one delayed retry after transient failure, without repeatedly
     * hammering the free road-data service while stopped in the same region. */
    fun canRetryRegion(attempts: Int, succeeded: Boolean, lastAttemptAt: Long?, now: Long): Boolean =
        attempts == 1 && !succeeded && lastAttemptAt != null &&
            now >= lastAttemptAt && now - lastAttemptAt >= 120_000L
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
        if (arrived || match.ambiguousProgress || accuracy == null || !accuracy.isFinite() || accuracy !in 0f..10f ||
            !match.distanceToRouteMeters.isFinite() || match.distanceToRouteMeters !in 0.0..8.0 ||
            (turnMeters != null && (!turnMeters.isFinite() || turnMeters <= 50.0)) ||
            !match.progressFraction.isFinite() || match.progressFraction !in 0.0..1.0 ||
            !match.remainingDistanceMeters.isFinite() || match.remainingDistanceMeters < 0.0) return null
        val i = match.segmentIndex
        val values = limits ?: return null
        val current = values.getOrNull(i) ?: return null
        if (i > 0 && values.getOrNull(i - 1) != current) return null
        if (i < values.lastIndex && values.getOrNull(i + 1) != current) return null
        return current
    }
}
