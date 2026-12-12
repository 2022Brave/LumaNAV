package com.example.core.cockpit
import com.example.data.model.DashboardSplitRatio

internal object CockpitSizing {
    fun hudScale(value: Float): Float = if (value.isFinite()) value.coerceIn(0.85f, 1.20f) else 1f
    fun instrumentWeight(ratio: DashboardSplitRatio, widthDp: Float): Float {
        val preferred = when (ratio) {
            DashboardSplitRatio.FULL_MAPS -> 0.25f
            DashboardSplitRatio.FULL_MUSIC -> 0.38f
            else -> ratio.mediaWeight
        }
        return preferred.coerceIn(if (widthDp < 540f) 0.34f else 0.25f, 0.50f)
    }
}

internal class FlatHudGesture {
    private var armed = false
    private var uprightSince: Long? = null
    private var flatSince: Long? = null
    private var last: Long? = null
    fun reset() { armed = false; uprightSince = null; flatSince = null; last = null }
    fun update(x: Float,y: Float,z: Float,now: Long,stopped: Boolean): Boolean {
        if (!stopped || !x.isFinite() || !y.isFinite() || !z.isFinite()) { reset(); return false }
        val prev = last
        if (prev != null && (now <= prev || now - prev > 500L)) reset()
        last = now
        val gravity = kotlin.math.sqrt(x*x+y*y+z*z)
        if (gravity !in 8f..11.5f) { reset(); return false }
        val flat = kotlin.math.abs(x) < 2f && kotlin.math.abs(y) < 2f && z > 8.5f
        val upright = kotlin.math.abs(x) > 5f || kotlin.math.abs(y) > 5f
        if (upright) {
            flatSince = null
            val since = uprightSince ?: now.also { uprightSince = it }
            if (now - since >= 800L) armed = true
        } else {
            uprightSince = null
            if (!flat || !armed) flatSince = null
            else {
                val since = flatSince ?: now.also { flatSince = it }
                if (now - since >= 1500L) { reset(); return true }
            }
        }
        return false
    }
}
