package com.example.data.maps

import kotlin.math.ceil

data class RouteManeuver(val distanceFromStartMeters: Double, val road: String, val instruction: String,
    val lanes: List<NavigationLane> = emptyList())

data class NavigationProgress(
    val fraction: Double, val remainingMeters: Double, val remainingMinutes: Int,
    val maneuver: RouteManeuver?, val distanceToManeuver: Double, val arrived: Boolean,
    val followingManeuver: RouteManeuver? = null, val gapToFollowingMeters: Double? = null
)

fun isTrustedNavigationFix(fresh: Boolean, ageMillis: Long, accuracyMeters: Float?): Boolean =
    fresh && ageMillis in 0..com.example.data.sensor.GpsReadingPolicy.LIVE_FIX_FRESHNESS_MILLIS && accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters in 0f..35f

/** Provider distances are mapped onto geometric progress. Reject abrupt forward jumps
 * (loops/parallel roads), preserve monotonic progress, and require sustained endpoint proximity.
 * ETA is an estimate scaled from the provider's initial duration, not live traffic.
 */
class NavigationProgressTracker(
    private val routeMeters: Double,
    private val initialMinutes: Int,
    maneuvers: List<RouteManeuver>,
    private val routeRequestedAt: Long? = null
) {
    private val steps = maneuvers.filter { it.distanceFromStartMeters.isFinite() &&
        it.distanceFromStartMeters in 0.0..(routeMeters + 100.0) }.sortedBy { it.distanceFromStartMeters }
    private var along = 0.0
    private var lastAcceptedAt: Long? = null
    private var lastAcceptedSpeed: Int? = null
    private var lastEvaluatedAt: Long? = null
    fun isNewObservation(now: Long): Boolean = now >= 0L &&
        (routeRequestedAt == null || now >= routeRequestedAt) &&
        (lastEvaluatedAt?.let { now > it } ?: true)
    private var nearEndSince: Long? = null
    private var arrivalFixes = 0
    private var stepIndex = 0
    val progressFraction: Double get() = if (routeMeters > 0.0) along / routeMeters else 0.0

    private fun allowedAdvance(now: Long, speed: Int?, accuracy: Float?): Double {
        val previous = lastAcceptedAt ?: routeRequestedAt ?: return 200.0
        val dt = ((now - previous) / 1000.0).coerceIn(0.0, 120.0)
        val broadLimit = 200.0 + dt * 55.0
        // Keep the broad recovery window across outages and initial route responses.
        // Within a continuous run, however, a nearby folded leg must be physically
        // reachable at the measured speeds (with generous acceleration/GPS slack).
        val oldSpeed = lastAcceptedSpeed
        if (lastAcceptedAt == null || oldSpeed == null || speed == null ||
            oldSpeed !in 0..300 || speed !in 0..300 || dt > 10.0 ||
            accuracy == null || accuracy !in 0f..35f) return broadLimit
        return minOf(broadLimit, 30.0 + accuracy * 2.0 +
            dt * (maxOf(oldSpeed, speed) / 3.6 * 1.6 + 8.0))
    }

    fun matchWindow(now: Long, speedKmh: Int? = null, accuracy: Float? = null): ClosedFloatingPointRange<Double> {
        if (!routeMeters.isFinite() || routeMeters <= 0.0) return 0.0..1.0
        return ((along - 80.0) / routeMeters).coerceIn(0.0, 1.0)..((along + allowedAdvance(now, speedKmh, accuracy)) / routeMeters).coerceIn(0.0, 1.0)
    }

    /** Evaluate direction against the current unadvanced maneuver, not a turn
     * already skipped by a questionable position. */
    fun distanceToCurrentManeuver(): Double? = steps.getOrNull(stepIndex)?.let {
        (it.distanceFromStartMeters - along).coerceAtLeast(0.0)
    }

    /** Directional contradiction is only useful away from known maneuver
     * boundaries. Check the observed projection as well as accepted progress:
     * after an outage the vehicle may already be at a junction even when the
     * last accepted position is much farther away. After the final maneuver,
     * the route endpoint remains a real boundary, not an unknown distance. */
    fun directionClearanceMeters(match: RouteMatch): Double? {
        if (!routeMeters.isFinite() || routeMeters <= 0.0 ||
            !match.progressFraction.isFinite() || match.progressFraction !in 0.0..1.0) return null
        val projected = match.progressFraction * routeMeters
        var clearance = minOf(projected, routeMeters - projected,
            distanceToCurrentManeuver() ?: (routeMeters - along).coerceAtLeast(0.0))
        for (step in steps) {
            clearance = minOf(clearance, kotlin.math.abs(step.distanceFromStartMeters - projected))
            if (step.distanceFromStartMeters >= projected) break
        }
        return clearance
    }

    fun invalidateFix() {
        nearEndSince = null
        arrivalFixes = 0
    }

    fun update(match: RouteMatch, accuracy: Float?, distanceToEndpoint: Double, now: Long,
        directionConflict: Boolean = false, speedKmh: Int? = null): NavigationProgress? {
        if (!isNewObservation(now)) return null
        lastEvaluatedAt = now
        if (directionConflict || match.ambiguousProgress) { invalidateFix(); return null }
        if (!isTrustedNavigationFix(true, 0L, accuracy) || !routeMeters.isFinite() || routeMeters <= 0.0 ||
            !match.progressFraction.isFinite() || match.progressFraction !in 0.0..1.0 ||
            !match.distanceToRouteMeters.isFinite() || match.distanceToRouteMeters < 0.0 ||
            match.distanceToRouteMeters > maxOf(30.0, accuracy!! * 1.5)) {
            invalidateFix()
            return null
        }
        val projected = match.progressFraction.coerceIn(0.0, 1.0) * routeMeters
        val previous = lastAcceptedAt
        if (previous != null && now <= previous) return null
        if (now < 0L || (routeRequestedAt != null && now < routeRequestedAt)) return null
        val allowed = allowedAdvance(now, speedKmh, accuracy)
        if (projected > along + allowed || projected < along - 80.0) {
            invalidateFix()
            return null
        }
        if (previous != null && now - previous > 10_000L) invalidateFix()
        val stationary = previous != null && now - previous in 1L..10_000L &&
            lastAcceptedSpeed == 0 && speedKmh == 0
        lastAcceptedAt = now
        lastAcceptedSpeed = speedKmh
        // Do not repeatedly ratchet travelled distance forward from stopped GPS drift.
        if (!stationary) along = maxOf(along, projected)
        while (stepIndex < steps.size) {
            val step = steps[stepIndex]
            val gap = steps.getOrNull(stepIndex + 1)?.let { it.distanceFromStartMeters - step.distanceFromStartMeters }
            val margin = if (gap == null) 15.0 else (gap * 0.35).coerceIn(1.0, 15.0)
            if (along <= step.distanceFromStartMeters + margin) break
            stepIndex++
        }
        val remaining = (routeMeters - along).coerceAtLeast(0.0)
        // Passing the pin at road speed or waiting at a junction before the
        // final turn is not evidence of arrival.
        val pendingTurn = steps.getOrNull(stepIndex)?.distanceFromStartMeters?.let {
            it > along + 4.0 && it < routeMeters - 5.0
        } == true
        val nearEnd = !pendingTurn && (speedKmh == null || speedKmh in 0..15) &&
            remaining <= 35.0 && routeMeters - projected <= 35.0 &&
            distanceToEndpoint.isFinite() && distanceToEndpoint in 0.0..35.0 && accuracy <= 20f
        if (nearEnd) {
            if (nearEndSince == null) nearEndSince = now
            arrivalFixes++
        } else invalidateFix()
        val arrived = nearEnd && arrivalFixes >= 3 && now - (nearEndSince ?: now) >= 4_000L
        val next = steps.getOrNull(stepIndex)
        val following = steps.getOrNull(stepIndex + 1)
        val gap = if (next != null && following != null) following.distanceFromStartMeters - next.distanceFromStartMeters else null
        val closePair = !arrived && gap != null && gap in 1.0..60.0 &&
            next != null && next.distanceFromStartMeters - along <= 200.0
        return NavigationProgress(along / routeMeters, remaining,
            ceil(initialMinutes.coerceAtLeast(1) * remaining / routeMeters).toInt(),
            next, ((next?.distanceFromStartMeters ?: along) - along).coerceAtLeast(0.0), arrived,
            following.takeIf { closePair }, gap.takeIf { closePair })
    }
}
