package com.example.core.performance

import kotlin.math.ceil

internal data class FrameTimingSummary(val samples: Int, val meanMs: Double, val p95Ms: Double, val droppedReports: Long, val overBudget: Int)

/** Bounded aggregate of Window frame timing; not MapLibre FPS or GPU utilization. */
internal class FrameTimingAccumulator(private val capacity: Int = 4096) {
    private val durations = ArrayList<Double>()
    private var dropped = 0L
    private var late = 0
    fun record(totalNs: Long, deadlineNs: Long, reportsDropped: Int) {
        dropped += reportsDropped.coerceAtLeast(0)
        if (totalNs <= 0 || durations.size >= capacity) return
        durations.add(totalNs / 1_000_000.0)
        if (deadlineNs > 0 && totalNs > deadlineNs) late++
    }
    fun summary(): FrameTimingSummary {
        if (durations.isEmpty()) return FrameTimingSummary(0, 0.0, 0.0, dropped, 0)
        val sorted = durations.sorted()
        return FrameTimingSummary(sorted.size, sorted.average(),
            sorted[(ceil(sorted.size * .95).toInt() - 1).coerceIn(0, sorted.lastIndex)], dropped, late)
    }
}

internal fun canRunRefractionLab(sdk: Int, hardware: Boolean, parked: Boolean, saver: Boolean, thermal: Int, reducedMotion: Boolean): Boolean =
    sdk >= 33 && hardware && parked && !saver && thermal in 0..1 && !reducedMotion
