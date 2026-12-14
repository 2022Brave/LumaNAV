package com.example.ui.components

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt
import com.example.core.cockpit.NavigationFramingPolicy

/** Avoid starting a new camera animation for sub-metre GPS noise or minor heading jitter. */
internal class MapCameraUpdatePolicy {
    private data class Target(val lat: Double, val lon: Double, val heading: Double, val tilted: Boolean, val ambient: Boolean, val framing: NavigationFramingPolicy.Profile?)
    private var target: Target? = null
    fun reset() { target = null }
    fun shouldUpdate(lat: Double, lon: Double, heading: Double, tilted: Boolean, ambient: Boolean, framing: NavigationFramingPolicy.Profile? = null, moving: Boolean = false): Boolean {
        if (!lat.isFinite() || !lon.isFinite() || !heading.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        val previous = target
        if (previous != null && previous.tilted == tilted && previous.ambient == ambient && previous.framing == framing) {
            val dy = (lat - previous.lat) * 111_320.0
            val longitudeDelta = ((lon - previous.lon + 540.0) % 360.0) - 180.0
            val dx = longitudeDelta * 111_320.0 * cos(Math.toRadians(lat))
            val distance = sqrt(dx * dx + dy * dy)
            val angle = abs(((heading - previous.heading + 540.0) % 360.0) - 180.0)
            if (distance < (if (ambient) 8.0 else if (moving) 1.0 else 2.5) && angle < (if (ambient) 15.0 else if (moving) 3.0 else 5.0)) return false
        }
        target = Target(lat, lon, heading, tilted, ambient, framing)
        return true
    }
}

/** One automatic retry; explicit user action or style change renews the budget. */
internal class MapRecoveryBudget {
    private var consumed = false
    fun tryConsume(): Boolean {
        if (consumed) return false
        consumed = true
        return true
    }
    fun reset() { consumed = false }
}
