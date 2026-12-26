package com.example.core.performance

import kotlin.math.roundToInt

enum class PerformanceProfile(val label: String, val description: String) {
    ADAPTIVE("Intelligent adaptive", "High refresh at the current resolution when cool; workload adapts to heat, memory and power."),
    MAXIMUM("Maximum performance", "Request the fastest available display mode, preferring more pixels at equal refresh."),
    BALANCED("Balanced", "Prefer up to 60 Hz for sustained journeys."),
    EFFICIENCY("Efficiency", "Prefer up to 60 Hz, cap map rendering at 30 FPS and reduce motion.");

    companion object {
        fun fromStored(value: String?): PerformanceProfile =
            entries.firstOrNull { it.name == value } ?: ADAPTIVE
    }
}

data class DisplayModeSpec(val id: Int, val width: Int, val height: Int, val hz: Float)

data class PerformanceDecision(
    val requestedModeId: Int = 0,
    val requestedHz: Float = 0f,
    val mapFps: Int = 60,
    val reduceMotion: Boolean = false,
    val reason: String = "System default"
)

object DisplayPerformancePolicy {
    /** Host virtual display has its own budget; never infer phone panel refresh. */
    internal fun hostMapFps(refreshHz: Float?, saver: Boolean, lowRam: Boolean, thermalStatus: Int): Int {
        val refresh = refreshHz?.takeIf { it.isFinite() && it >= 1f }?.roundToInt() ?: 60
        val cap = when {
            thermalStatus >= 4 -> 20
            saver || lowRam || thermalStatus >= 2 -> 30
            else -> 60
        }
        return minOf(refresh, cap).coerceAtLeast(1)
    }
    // Use the Android thermal status scale (0 none, 2 moderate, 3 serious).
    // Mode selection is pure so it can be tested without device-specific APIs.
    fun decide(
        profile: PerformanceProfile,
        current: DisplayModeSpec,
        supported: List<DisplayModeSpec>,
        aod: Boolean,
        batterySaver: Boolean,
        thermalStatus: Int,
        systemReducedMotion: Boolean,
        deviceConstrained: Boolean = false,
        memoryPressure: Boolean = false
    ): PerformanceDecision {
        val modes = (supported + current).filter {
            it.width > 0 && it.height > 0 && it.hz.isFinite() && it.hz > 0
        }.distinctBy { it.id }
        val lowWorkload = aod || batterySaver || thermalStatus >= 2 || profile == PerformanceProfile.EFFICIENCY ||
            deviceConstrained || memoryPressure
        if (modes.isEmpty()) return PerformanceDecision(
            mapFps = if (thermalStatus >= 4) 20 else if (lowWorkload) 30 else 60,
            reduceMotion = lowWorkload || systemReducedMotion,
            reason = "Display modes unavailable"
        )
        val sameResolution = modes.filter { it.width == current.width && it.height == current.height }
            .ifEmpty { modes }
        val limited = aod || batterySaver || thermalStatus >= 2 ||
            profile == PerformanceProfile.BALANCED || profile == PerformanceProfile.EFFICIENCY ||
            deviceConstrained || memoryPressure
        val maximum = profile == PerformanceProfile.MAXIMUM && !limited && !systemReducedMotion
        val pool = if (maximum) modes else sameResolution
        val selected = if (limited) {
            val limit = if (aod || thermalStatus >= 3) 30f else 60f
            pool.filter { it.hz <= limit + 0.1f }.maxByOrNull { it.hz }
                ?: pool.minByOrNull { it.hz }!!
        } else {
            pool.maxWithOrNull(compareBy<DisplayModeSpec> { it.hz }
                .thenBy { it.width.toLong() * it.height })!!
        }
        val mapBudget = when {
            thermalStatus >= 4 -> 20
            lowWorkload -> 30
            maximum -> Int.MAX_VALUE
            profile == PerformanceProfile.ADAPTIVE && thermalStatus in 0..1 && !systemReducedMotion -> 120
            else -> 60
        }
        val mapFps = minOf(selected.hz.roundToInt().coerceAtLeast(1), mapBudget)
        val reason = when {
            aod -> "AOD power saving"
            thermalStatus >= 3 -> "Thermal protection"
            thermalStatus >= 2 -> "Moderate heat"
            batterySaver -> "Android battery saver"
            memoryPressure -> "System memory pressure"
            deviceConstrained -> "Constrained hardware"
            else -> profile.label
        }
        return PerformanceDecision(
            requestedModeId = if (maximum) selected.id else 0,
            requestedHz = selected.hz,
            mapFps = mapFps,
            reduceMotion = lowWorkload || systemReducedMotion,
            reason = reason
        )
    }
}
