package com.example.core.cockpit

import kotlin.math.abs
import kotlin.math.roundToInt

internal object MapFacingPolicy {
    data class Facing(val degrees: Int?, val label: String)
    fun choose(course: Int?, compass: Int?, last: Int?, retainedCourse: Int? = null): Facing = when {
        course != null -> Facing(course.mod(360), "TRAVEL UP")
        retainedCourse != null -> Facing(retainedCourse.mod(360), "LAST TRAVEL HEADING")
        compass != null -> Facing(compass.mod(360), "COMPASS UP")
        last != null -> Facing(last.mod(360), "LAST HEADING")
        else -> Facing(null, "HEADING UNAVAILABLE")
    }
    // A course describes the vehicle. A compass describes the device and is
    // useful only before the first measured course of a live session.
    fun marker(live: Boolean, course: Int?, retained: Int?, facing: Int): Int? =
        if (live) (course ?: retained ?: facing).mod(360) else null

    fun canSnap(progress: Double, offsetMeters: Double): Boolean =
        progress > 0.0 && progress < 1.0 && offsetMeters in 0.0..8.0

    fun display(facing: Facing): String {
        val degrees = facing.degrees ?: return "UNAVAILABLE"
        val compass = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val cardinal = compass[((degrees.mod(360) + 22.5) / 45.0).toInt() % 8]
        return "$cardinal · ${degrees.mod(360).toString().padStart(3, '0')}°"
    }

    fun smooth(previous: Int?, next: Int): Int {
        if (previous == null) return next.mod(360)
        val delta = ((next - previous + 540) % 360) - 180
        return if (abs(delta) < 3) previous else (previous + (delta * 0.4f).roundToInt()).mod(360)
    }
}
