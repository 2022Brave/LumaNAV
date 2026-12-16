package com.example.ui.components

/** Uses measured render callback cadence, not panel FPS. Hysteresis avoids profile flapping. */
internal class MapWorkloadGuard {
    private var poor = 0
    private var good = 0
    private var limited = false
    private var changedAt = 0L
    private var lastSampleAt: Long? = null
    companion object {
        fun limitedFps(requested: Int): Int = if (requested > 60) 60 else minOf(45, requested)
    }
    fun observe(sample: MapCadenceSummary, requested: Int, now: Long): Boolean {
        if (requested < 60) {
            // A thermal/power cap already sheds work. Do not accumulate stale
            // evidence from a previous higher refresh profile.
            poor = 0; good = 0; lastSampleAt = null
            return limited
        }
        if (sample.intervals < 8 || !sample.p95Ms.isFinite() ||
            !sample.callbacksPerSecond.isFinite() || sample.callbacksPerSecond < 0.0 || sample.p95Ms < 0.0) return limited
        if (lastSampleAt?.let { now <= it || now - it > 15_000L } == true) {
            poor = 0
            good = 0
        }
        lastSampleAt = now
        val target = if (limited) limitedFps(requested) else requested
        val frameBudgetMs = 1000.0 / target
        // Low throughput with regular callback spacing can still indicate a
        // throttled renderer. Severe tail latency alone can also cause stutter.
        val slow = (sample.p95Ms > 2.2 * frameBudgetMs &&
            sample.callbacksPerSecond < target * 0.70) ||
            sample.callbacksPerSecond < target * 0.45 ||
            sample.p95Ms > 4.0 * frameBudgetMs
        val healthy = sample.callbacksPerSecond >= target * 0.85 &&
            sample.p95Ms <= 1.5 * frameBudgetMs
        when {
            slow -> { poor++; good = 0 }
            healthy -> { good++; poor = 0 }
            else -> { poor = 0; good = 0 }
        }
        if (!limited && poor >= 3) {
            limited = true; changedAt = now; poor = 0
        } else if (limited && good >= 5 && now - changedAt >= 30_000L) {
            limited = false; changedAt = now; good = 0
        }
        return limited
    }
}
