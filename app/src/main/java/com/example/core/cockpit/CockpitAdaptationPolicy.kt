package com.example.core.cockpit

enum class CockpitLightMode(val label: String) { DAY("Day"), NIGHT("Night") }

/** Deliberately wide hysteresis and dwell prevent tunnel/garage flicker.
 * Clock fallback is a local-hour approximation, not an astronomical sunset.
 */
internal class AmbientLightPolicy {
    private var mode: CockpitLightMode? = null
    private var candidate: CockpitLightMode? = null
    private var candidateAt = 0L

    fun update(lux: Float?, localHour: Int, now: Long): CockpitLightMode {
        val fallback = if (localHour in 7..18) CockpitLightMode.DAY else CockpitLightMode.NIGHT
        val reading = lux?.takeIf { it.isFinite() && it >= 0f }
        if (reading == null) {
            candidate = null
            mode = fallback
            return fallback
        }
        val current = mode ?: fallback
        val desired = when {
            reading >= 1000f -> CockpitLightMode.DAY
            reading <= 100f -> CockpitLightMode.NIGHT
            else -> current
        }
        if (desired == current) {
            candidate = null
        } else if (candidate != desired) {
            candidate = desired
            candidateAt = now
        } else if (now - candidateAt >= if (desired == CockpitLightMode.DAY) 5_000L else 8_000L) {
            mode = desired
            candidate = null
            return desired
        }
        mode = current
        return current
    }
}

/** Optional distraction reduction, not proof of driving or stationary state.
 * Once moving is observed, a lost/unreliable fix cannot unlock the controls.
 */
internal class DrivingFocusPolicy {
    private var restricted = false
    private var stoppedAt: Long? = null
    private var lastStopFix: Long? = null
    private fun resetStop() { stoppedAt = null; lastStopFix = null }
    fun update(enabled: Boolean, trusted: Boolean, speedKmh: Int, now: Long, fixElapsed: Long = now): Boolean {
        if (!enabled) {
            restricted = false
            resetStop()
            return false
        }
        if (!trusted || speedKmh < 0 || fixElapsed < 0 || now - fixElapsed !in 0L..5_000L) {
            resetStop()
            return restricted
        }
        if (speedKmh >= 8) {
            restricted = true
            resetStop()
        } else if (restricted && speedKmh <= 3) {
            val previous = lastStopFix
            if (previous == fixElapsed) return restricted
            if (previous != null && (fixElapsed < previous || fixElapsed - previous > 5_000L)) resetStop()
            lastStopFix = fixElapsed
            val start = stoppedAt ?: fixElapsed.also { stoppedAt = it }
            if (fixElapsed - start >= 12_000L) {
                restricted = false
                resetStop()
            }
        } else resetStop()
        return restricted
    }
}

internal fun nightBrightnessCap(manualBrightness: Int?, automatic: Boolean, existingOverride: Float): Float? {
    if (automatic || existingOverride >= 0f || manualBrightness == null || manualBrightness !in 1..255) return null
    val baseline = manualBrightness / 255f
    return baseline.takeIf { it > 0.35f }?.let { 0.35f }
}
