package com.example.core.cockpit

import kotlin.math.*

/** Camera-only policy: GPS puck and navigation engine remain independent.
 * Hysteresis avoids switching scale repeatedly in stop-and-go traffic.
 */
internal class NavigationFramingPolicy {
    data class Profile(val zoom: Double, val tilt: Double, val lookAheadMeters: Double)
    private var highway = false
    private var junction = false

    fun highwayMode(speedKmh: Int?): Boolean {
        highway = when {
            speedKmh == null || speedKmh !in 0..300 -> false
            highway -> speedKmh >= 52
            else -> speedKmh >= 65
        }
        return highway
    }

    fun profile(active: Boolean, speedKmh: Int?, turnMeters: Double?, hasTravelBearing: Boolean,
        ambient: Boolean, buildings: Boolean, wireframe: Boolean, forward: Boolean): Profile {
        // Speed controls zoom even if a valid course briefly disappears.
        // Course is still required for directional camera offset.
        val moving = active && speedKmh != null && speedKmh in 5..300
        if (!active || !moving) {
            highway = false; junction = false
            return Profile(if (ambient) 15.6 else if (wireframe) 15.8 else 16.2,
                if (buildings && !ambient && !wireframe) 40.0 else 0.0, 0.0)
        }
        val fast = highwayMode(speedKmh)
        junction = turnMeters != null && turnMeters.isFinite() && turnMeters >= 0 &&
            turnMeters <= if (junction) 260.0 else 180.0
        val zoom = when {
            junction && fast -> 15.8
            junction -> 17.1
            fast -> 14.1
            else -> 16.0
        }
        val tilt = if (ambient || wireframe) 0.0 else if (junction) 30.0 else if (fast) 42.0 else 36.0
        val ahead = if (!forward || ambient || !hasTravelBearing) 0.0
            else if (junction) 18.0 else if (fast) 100.0 else 35.0
        return Profile(zoom, tilt, ahead)
    }

    companion object {
        private val distance = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*(km|mi|ft|m)\s*$""", RegexOption.IGNORE_CASE)
        fun distanceMeters(label: String?): Double? {
            val m = distance.matchEntire(label.orEmpty()) ?: return null
            val n = m.groupValues[1].replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
            return n * when (m.groupValues[2].lowercase()) {
                "km" -> 1000.0
                "mi" -> 1609.344
                "ft" -> 0.3048
                else -> 1.0
            }
        }

        fun ribbonHorizon(speedKmh: Int?, turnMeters: Double?): Double {
            if (turnMeters != null && turnMeters.isFinite() && turnMeters in 0.0..180.0)
                return (turnMeters + 160.0).coerceIn(200.0, 340.0)
            return when {
                speedKmh == null || speedKmh !in 0..300 -> 900.0
                speedKmh >= 100 -> 4000.0
                speedKmh >= 65 -> 2200.0
                speedKmh >= 30 -> 1000.0
                else -> 600.0
            }
        }

        /** Shift only the camera target along measured course, not the location marker. */
        fun ahead(lat: Double, lon: Double, bearing: Int?, meters: Double): Pair<Double, Double> {
            if (bearing == null || !meters.isFinite() || meters <= 0 || !lat.isFinite() || !lon.isFinite() ||
                lat !in -90.0..90.0 || lon !in -180.0..180.0) return lat to lon
            val d = meters.coerceIn(0.0, 100.0) / 6371000.0
            val phi = Math.toRadians(lat)
            val lambda = Math.toRadians(lon)
            val theta = Math.toRadians(bearing.toDouble())
            val nextLat = asin((sin(phi) * cos(d) + cos(phi) * sin(d) * cos(theta)).coerceIn(-1.0, 1.0))
            val nextLon = lambda + atan2(sin(theta) * sin(d) * cos(phi), cos(d) - sin(phi) * sin(nextLat))
            return Math.toDegrees(nextLat) to ((Math.toDegrees(nextLon) + 540.0) % 360.0 - 180.0)
        }
    }
}
