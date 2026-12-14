package com.example.ui.components

import kotlin.math.ceil

internal data class MapCadenceSummary(val intervals: Int, val callbacksPerSecond: Double, val p95Ms: Double)

/** Render-completion callback spacing only during measured camera interpolation.
 * Not screen presentation FPS, GPU utilization or an idle frame-rate test.
 * Fixed memory; no location, disk persistence, network or per-frame UI invalidation. */
internal class MapFrameCadence {
    private var untilNs = 0L
    private var previousNs = 0L
    private val gaps = LongArray(30)
    private var count = 0

    @Synchronized fun open(nowNs: Long, durationMs: Int) {
        if (nowNs <= 0L || durationMs <= 0) return
        if (nowNs > untilNs) previousNs = 0L
        untilNs = maxOf(untilNs, nowNs + durationMs.coerceIn(1, 1500) * 1_000_000L)
    }
    @Synchronized fun record(nowNs: Long): MapCadenceSummary? {
        if (nowNs <= 0L || nowNs > untilNs) {
            previousNs = 0L
            return null
        }
        if (previousNs > 0L && nowNs > previousNs) gaps[count++] = nowNs - previousNs
        if (nowNs > previousNs) previousNs = nowNs
        return if (count >= gaps.size) drain() else null
    }
    @Synchronized fun stop(): MapCadenceSummary? {
        untilNs = 0L
        previousNs = 0L
        return drain()
    }
    private fun drain(): MapCadenceSummary? {
        val n = count
        count = 0
        if (n < 8) return null
        val values = gaps.copyOf(n).sortedArray()
        val meanNs = values.average()
        val p95 = values[(ceil(n * 0.95).toInt() - 1).coerceIn(0, n - 1)] / 1_000_000.0
        return MapCadenceSummary(n, if (meanNs > 0.0) 1_000_000_000.0 / meanNs else 0.0, p95)
    }
}
