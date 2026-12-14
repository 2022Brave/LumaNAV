package com.example.core.cockpit

import kotlin.math.*

/** Display-only route excerpt. Never changes navigation progress or invents a route. */
internal object RouteRibbonGeometry {
    data class Point(val x: Double, val y: Double)
    data class Prepared(val route: List<Pair<Double, Double>>, val meters: DoubleArray)
    data class Ribbon(val points: List<Point>, val headingUp: Boolean)
    private fun valid(p: Pair<Double, Double>): Boolean =
        p.first.isFinite() && p.second.isFinite() && p.first in -90.0..90.0 && p.second in -180.0..180.0
    private fun local(p: Pair<Double, Double>, origin: Pair<Double, Double>): Point {
        val lon = ((p.second - origin.second + 540.0) % 360.0) - 180.0
        return Point(lon * 111195.0 * cos(Math.toRadians(origin.first)), (p.first - origin.first) * 111195.0)
    }
    fun prepare(route: List<Pair<Double, Double>>): Prepared? {
        if (route.size < 2 || route.any { !valid(it) }) return null
        val meters = DoubleArray(route.size)
        for (i in 1 until route.size) {
            val d = local(route[i], route[i - 1])
            meters[i] = meters[i - 1] + hypot(d.x, d.y)
        }
        if (meters.last() <= 1.0 || !meters.last().isFinite()) return null
        return Prepared(route, meters)
    }
    fun excerpt(prepared: Prepared?, position: Pair<Double, Double>?, progress: Float,
                live: Boolean, accuracy: Float?, bearing: Int?, lookAheadMeters: Double = 900.0): Ribbon? {
        if (!live || prepared == null || position == null || !valid(position) ||
            accuracy == null || !accuracy.isFinite() || accuracy !in 0f..35f ||
            !progress.isFinite() || progress !in 0f..1f) return null
        val meters = prepared.meters
        val route = prepared.route
        val along = meters.last() * progress
        val horizon = lookAheadMeters.takeIf { it.isFinite() }?.coerceIn(100.0, 5000.0) ?: 900.0
        val end = minOf(meters.last(), along + horizon)
        if (end - along < 1.0) return null
        var segment = meters.binarySearch(along).let { if (it >= 0) it else -it - 2 }.coerceIn(0, route.lastIndex - 1)
        fun at(distance: Double): Point {
            while (segment < route.lastIndex - 1 && meters[segment + 1] <= distance) segment++
            val a = local(route[segment], position)
            val b = local(route[segment + 1], position)
            val length = meters[segment + 1] - meters[segment]
            val f = if (length > 0.0) ((distance - meters[segment]) / length).coerceIn(0.0, 1.0) else 0.0
            return Point(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
        }
        val first = at(along)
        // Hide the ribbon when shared progress no longer matches the live position.
        if (hypot(first.x, first.y) > maxOf(35.0, accuracy * 1.5)) return null
        val radians = Math.toRadians((bearing ?: 0).toDouble())
        val c = cos(radians); val s = sin(radians)
        fun rotate(p: Point) = Point(p.x * c - p.y * s, p.x * s + p.y * c)
        // Keep original corners; bound work and stop rather than bridge unknown geometry.
        val points = mutableListOf(rotate(first))
        var i = segment + 1
        while (i < route.size && meters[i] < end && points.size < 255) {
            points += rotate(local(route[i], position))
            i++
        }
        if (points.size < 255) points += rotate(at(end))
        if (points.size < 2) return null
        return Ribbon(points, bearing != null)
    }
}
