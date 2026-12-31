package com.example.data.maps

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt

data class RouteMatch(
    val distanceToRouteMeters: Double,
    val remainingDistanceMeters: Double,
    val progressFraction: Double,
    val segmentIndex: Int,
    val headingErrorDegrees: Double? = null,
    val distanceFromSegmentEndMeters: Double? = null,
    val straightCorridorClearanceMeters: Double? = null,
    val ambiguousProgress: Boolean = false
)

/** Presentation states are shared across phone, HUD, AOD and car hosts. */
internal object RoutePositionStatus {
    const val UNCERTAIN = "Route position uncertain"
    fun allowsMarkerSnap(instruction: String): Boolean = when (instruction) {
        UNCERTAIN, "Matching current route position", "Rechecking route position", "Waiting for GPS fix" -> false
        else -> true
    }
}

private fun validCoordinate(lat: Double, lon: Double) =
    lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

private fun longitudeDelta(delta: Double) = ((delta + 540.0) % 360.0) - 180.0

/** Precompute geodesic lengths once per route. Prefer a plausible nearby segment at
 * crossings rather than jumping to a distant part of the journey. Still return
 * the global match if the local corridor is not close to the GPS observation.
 */
class PreparedRoute internal constructor(private val route: List<Pair<Double, Double>>,
    private val pruneGlobalSearch: Boolean = true) {
    /** Route-order blocks bound the same local-plane geometry used by candidateAt.
     * They accelerate the global fallback without dropping any plausible candidate. */
    private data class SegmentBlock(val start: Int, val endExclusive: Int,
        val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double) {
        fun lowerBoundMeters(latitude: Double, longitude: Double, cosLat: Double): Double {
            val dy = when {
                latitude < minLat -> minLat - latitude
                latitude > maxLat -> latitude - maxLat
                else -> 0.0
            }
            // A block crossing the date line (or spanning a hemisphere) uses
            // latitude only. For ordinary blocks, circular longitude distance
            // to the bounding interval is a conservative lower bound even when
            // the observation wraps at +/-180 degrees.
            val dx = when {
                maxLon - minLon >= 180.0 || longitude in minLon..maxLon -> 0.0
                else -> minOf(abs(longitudeDelta(minLon - longitude)),
                    abs(longitudeDelta(maxLon - longitude))) * cosLat
            }
            return Math.toRadians(sqrt(dx * dx + dy * dy)) * 6_371_000.0
        }
    }
    private val blocks: List<SegmentBlock> = if (!pruneGlobalSearch || route.lastIndex < 64)
        emptyList() else buildList {
        for (start in 0 until route.lastIndex step 32) {
            val endExclusive = minOf(start + 32, route.lastIndex)
            var minLat = route[start].first
            var maxLat = minLat
            var minLon = route[start].second
            var maxLon = minLon
            for (vertex in start + 1..endExclusive) {
                val (lat, lon) = route[vertex]
                minLat = minOf(minLat, lat); maxLat = maxOf(maxLat, lat)
                minLon = minOf(minLon, lon); maxLon = maxOf(maxLon, lon)
            }
            add(SegmentBlock(start, endExclusive, minLat, maxLat, minLon, maxLon))
        }
    }
    private val cumulative = DoubleArray(route.size)
    private val segmentLatRadians = DoubleArray(route.size - 1)
    private val segmentLonRadians = DoubleArray(route.size - 1)
    init {
        for (i in 1 until route.size) {
            val a = route[i - 1]
            val b = route[i]
            val dLat = Math.toRadians(b.first - a.first)
            val dLon = Math.toRadians(longitudeDelta(b.second - a.second))
            segmentLatRadians[i-1] = dLat
            segmentLonRadians[i-1] = dLon
            val h = (kotlin.math.sin(dLat / 2).let { it * it } +
                cos(Math.toRadians(a.first)) * cos(Math.toRadians(b.first)) *
                kotlin.math.sin(dLon / 2).let { it * it }).coerceIn(0.0, 1.0)
            cumulative[i] = cumulative[i - 1] + 2.0 * 6_371_000.0 * kotlin.math.asin(sqrt(h))
        }
    }
    val lengthMeters: Double get() = cumulative.last()
    internal fun distanceAtVertex(index: Int): Double? = cumulative.getOrNull(index)

    /** Interpolate by physical distance, independent of vertex density. */
    fun pointAtFraction(fraction: Double): Pair<Double, Double> {
        val distance = fraction.coerceIn(0.0, 1.0) * lengthMeters
        val found = cumulative.binarySearch(distance)
        val index = (if (found >= 0) found else -found-1).coerceIn(1, route.lastIndex)
        val a = route[index - 1]
        val b = route[index]
        val span = cumulative[index] - cumulative[index - 1]
        val t = if (span > 0.0) ((distance - cumulative[index - 1]) / span).coerceIn(0.0, 1.0) else 0.0
        return (a.first + (b.first - a.first) * t) to
            longitudeDelta(a.second + longitudeDelta(b.second - a.second) * t)
    }

    /** Remaining route only, starting at the accepted geometric progress.
     * Never independently snap the current GPS observation to another leg.
     * Distance interpolation preserves uneven vertex spacing and loop order. */
    fun remainingPoints(fraction: Double): List<Pair<Double, Double>> {
        if (!fraction.isFinite() || fraction !in 0.0..1.0 || fraction >= 1.0) return emptyList()
        if (fraction == 0.0) return route
        val distance = fraction * lengthMeters
        // Upper bound also skips consecutive vertices at the same distance.
        var lo = 1
        var hi = cumulative.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (cumulative[mid] <= distance) lo = mid + 1 else hi = mid
        }
        if (lo >= route.size) return emptyList()
        val start = pointAtFraction(fraction)
        return buildList(route.size - lo + 1) {
            add(start)
            for (i in lo until route.size) {
                if (route[i] != last()) add(route[i])
            }
        }.takeIf { it.size >= 2 }.orEmpty()
    }

    fun match(latitude: Double, longitude: Double, preferredFraction: Double? = null,
        allowedFraction: ClosedFloatingPointRange<Double>? = null,
        travelBearing: Int? = null, horizontalAccuracyMeters: Float? = null): RouteMatch? {
        if (!validCoordinate(latitude, longitude) || lengthMeters <= 0.0) return null
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.000001)
        val preferred = preferredFraction?.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0)
        val bearing = travelBearing?.takeIf { it in 0..359 }
        // Compare physically reachable portions of the planned route, not every
        // nearby leg or an imagined unplanned road level.
        val ambiguityRadius = horizontalAccuracyMeters
            ?.takeIf { it.isFinite() && it in 0f..35f }
            ?.let { (it.toDouble() + 2.0).coerceIn(5.0, 37.0) }
        val nearby = if (ambiguityRadius != null && allowedFraction != null) mutableListOf<RouteMatch>() else null
        fun withAmbiguity(match: RouteMatch): RouteMatch {
            if (ambiguityRadius == null || nearby == null ||
                match.distanceToRouteMeters > ambiguityRadius ||
                allowedFraction == null || match.progressFraction !in allowedFraction) return match
            val point = pointAtFraction(match.progressFraction)
            val ambiguous = nearby.any { other ->
                val apart = abs(other.progressFraction - match.progressFraction) * lengthMeters
                val clearlyDifferentDirection = (match.headingErrorDegrees ?: 180.0) <= 35.0 &&
                    (other.headingErrorDegrees ?: 0.0) >= 75.0
                if (apart < 30.0 || clearlyDifferentDirection) return@any false
                // Preserve the existing conservative check for widely separated
                // progress where both plausible legs are within 25 m.
                if (apart >= 60.0 && match.distanceToRouteMeters <= 25.0 &&
                    other.distanceToRouteMeters <= 25.0) return@any true
                // Nearby projections may be on one densely sampled straight road.
                // A substantial along-route detour relative to their physical
                // separation is evidence of distinct reachable route legs, even
                // on short folded junctions (< 60 m of route separation).
                val otherPoint = pointAtFraction(other.progressFraction)
                val dx = Math.toRadians(longitudeDelta(otherPoint.second - point.second)) * cosLat
                val dy = Math.toRadians(otherPoint.first - point.first)
                val chord = sqrt(dx * dx + dy * dy) * 6_371_000.0
                apart - chord >= 25.0 && apart >= 1.6 * chord
            }
            return if (ambiguous) match.copy(ambiguousProgress = true) else match
        }
        // Encoded routes can have a vertex every few metres on a straight
        // highway. Vertex proximity alone is not junction proximity. Evaluate
        // a bounded tangent around the winning match; do not add work to each
        // candidate or claim to identify vertically overlapping roads.
        fun withCorridorEvidence(match: RouteMatch): RouteMatch {
            if (bearing == null || (match.headingErrorDegrees ?: 0.0) < 135.0 ||
                (match.distanceFromSegmentEndMeters ?: 0.0) >= 18.0) return match
            val along = match.progressFraction * lengthMeters
            if (along < 18.0 || lengthMeters - along < 18.0) return match
            val segment = match.segmentIndex
            val expected = Math.toDegrees(kotlin.math.atan2(
                segmentLonRadians[segment] * cosLat, segmentLatRadians[segment]))
            val offsets = doubleArrayOf(-18.0, -9.0, 0.0, 9.0, 18.0)
            var previous = pointAtFraction((along + offsets[0]) / lengthMeters)
            for (i in 1 until offsets.size) {
                val point = pointAtFraction((along + offsets[i]) / lengthMeters)
                val dx = Math.toRadians(longitudeDelta(point.second - previous.second)) * cosLat
                val dy = Math.toRadians(point.first - previous.first)
                val chord = sqrt(dx * dx + dy * dy) * 6_371_000.0
                val heading = Math.toDegrees(kotlin.math.atan2(dx, dy))
                val deviation = abs(((heading - expected + 540.0) % 360.0) - 180.0)
                // Reject bends, backtracking and degenerate chords. Each chord
                // covers nine metres of route geometry, independently of vertices.
                if (chord < 7.0 || deviation > 20.0) return match
                previous = point
            }
            return match.copy(straightCorridorClearanceMeters = 18.0)
        }
        var best: RouteMatch? = null
        var local: RouteMatch? = null
        // Direction is only a tie-breaker for nearby plausible segments;
        // it cannot hide the actual geometric distance from the route.
        fun score(m: RouteMatch): Double = m.distanceToRouteMeters +
            (m.headingErrorDegrees?.let { (it / 90.0).coerceIn(0.0, 2.0) * 5.0 } ?: 0.0)
        fun better(candidate: RouteMatch, old: RouteMatch?): Boolean {
            if (old == null) return true
            if (score(candidate) < score(old) - 0.01) return true
            return preferred != null && abs(score(candidate) - score(old)) <= 0.01 &&
                abs(candidate.progressFraction - preferred) < abs(old.progressFraction - preferred)
        }
        fun candidateAt(i: Int): RouteMatch? {
            val a = route[i]
            val ax = Math.toRadians(longitudeDelta(a.second - longitude)) * cosLat
            val ay = Math.toRadians(a.first - latitude)
            val dx = segmentLonRadians[i] * cosLat
            val dy = segmentLatRadians[i]
            val squared = dx * dx + dy * dy
            if (squared <= 1e-18) return null
            val t = (-(ax * dx + ay * dy) / squared).coerceIn(0.0, 1.0)
            val x = ax + t * dx
            val y = ay + t * dy
            val along = cumulative[i] + (cumulative[i + 1] - cumulative[i]) * t
            val error = bearing?.let {
                val direction = (Math.toDegrees(kotlin.math.atan2(dx, dy)) + 360.0) % 360.0
                abs(((direction - it + 540.0) % 360.0) - 180.0)
            }
            val endClearance = minOf(t, 1.0 - t) * (cumulative[i + 1] - cumulative[i])
            return RouteMatch(sqrt(x*x + y*y) * 6_371_000.0,
                (lengthMeters - along).coerceAtLeast(0.0), (along / lengthMeters).coerceIn(0.0, 1.0), i,
                error, endClearance)
        }
        if (allowedFraction != null && allowedFraction.start.isFinite() && allowedFraction.endInclusive.isFinite()) {
            fun vertexAt(distance: Double): Int {
                val found = cumulative.binarySearch(distance)
                return if (found >= 0) found else (-found - 1)
            }
            val start = (vertexAt(allowedFraction.start.coerceIn(0.0, 1.0) * lengthMeters) - 2).coerceAtLeast(0)
            val end = (vertexAt(allowedFraction.endInclusive.coerceIn(0.0, 1.0) * lengthMeters) + 1).coerceAtMost(route.lastIndex - 1)
            for (i in start..end) {
                val candidate = candidateAt(i) ?: continue
                if (candidate.progressFraction in allowedFraction) {
                    if (ambiguityRadius != null && candidate.distanceToRouteMeters <= ambiguityRadius)
                        nearby?.add(candidate)
                    if (better(candidate, local)) local = candidate
                }
            }
            local?.takeIf { it.distanceToRouteMeters <= 7.98 &&
                (it.headingErrorDegrees == null || it.headingErrorDegrees <= 60.0) }?.let { return withCorridorEvidence(withAmbiguity(it)) }
        }
        fun scan(start: Int, endExclusive: Int) {
            for (i in start until endExclusive) {
                val candidate = candidateAt(i) ?: continue
                if (better(candidate, best)) best = candidate
                if (allowedFraction != null && candidate.progressFraction in allowedFraction && better(candidate, local)) local = candidate
            }
        }
        if (blocks.isEmpty()) scan(0, route.lastIndex)
        else for (block in blocks) {
            val lowerBound = block.lowerBoundMeters(latitude, longitude, cosLat)
            // Both global and progress-window winners must be preserved.
            // Heading cost is nonnegative; include the tie epsilon and extra
            // floating-point slack before excluding any block. Keep route order
            // so preferred-progress and exact tie behavior remain deterministic.
            val canImproveGlobal = best?.let { lowerBound <= score(it) + 0.02 } ?: true
            val inWindow = allowedFraction != null &&
                cumulative[block.endExclusive] / lengthMeters + 1e-12 >= allowedFraction.start &&
                cumulative[block.start] / lengthMeters - 1e-12 <= allowedFraction.endInclusive
            val canImproveLocal = inWindow && (local?.let { lowerBound <= score(it) + 0.02 } ?: true)
            if (canImproveGlobal || canImproveLocal) scan(block.start, block.endExclusive)
        }
        val global = best ?: return null
        val selected = local?.takeIf {
            val directionContradicts = (it.headingErrorDegrees ?: 0.0) >= 135.0 &&
                (global.headingErrorDegrees ?: 180.0) <= 60.0 &&
                global.distanceToRouteMeters <= 25.0 &&
                global.distanceToRouteMeters <= it.distanceToRouteMeters + 8.0
            it.distanceToRouteMeters <= 25.0 &&
                it.distanceToRouteMeters <= global.distanceToRouteMeters + 8.0 && !directionContradicts
        } ?: global
        return withCorridorEvidence(withAmbiguity(selected))
    }
}

object RouteMatcher {
    fun prepare(route: List<Pair<Double, Double>>): PreparedRoute? =
        if (route.size < 2 || route.any { !validCoordinate(it.first, it.second) }) null
        else PreparedRoute(route.toList()).takeIf { it.lengthMeters > 0.0 }

    fun matchLocationToRoute(latitude: Double, longitude: Double, route: List<Pair<Double, Double>>): RouteMatch? =
        prepare(route)?.match(latitude, longitude)
}
