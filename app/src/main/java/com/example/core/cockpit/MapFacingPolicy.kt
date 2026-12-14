package com.example.core.cockpit

import kotlin.math.abs
import kotlin.math.roundToInt

internal object MapFacingPolicy {
    data class Facing(val degrees: Int?, val label: String)
    fun choose(course: Int?, compass: Int?, last: Int?): Facing = when {
        course != null -> Facing(course.mod(360), "TRAVEL UP")
        compass != null -> Facing(compass.mod(360), "COMPASS UP")
        last != null -> Facing(last.mod(360), "LAST HEADING")
        else -> Facing(null, "HEADING UNAVAILABLE")
    }
    fun smooth(previous: Int?, next: Int): Int {
        if (previous == null) return next.mod(360)
        val delta = ((next - previous + 540) % 360) - 180
        return if (abs(delta) < 3) previous else (previous + (delta * 0.4f).roundToInt()).mod(360)
    }
}
