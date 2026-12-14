package com.example.core.cockpit
import com.example.data.model.DashboardSplitRatio
import com.example.data.model.HudConfig
import com.example.data.model.HudCockpitStyle
import com.example.data.model.HudInstrumentProfile
import com.example.data.model.HudPosition

internal object CockpitSizing {
    fun hudScale(value: Float): Float = if (value.isFinite()) value.coerceIn(0.85f, 1.20f) else 1f
    fun profile(config: HudConfig, landscape: Boolean): HudInstrumentProfile {
        val stored = if (landscape) config.landscapeInstruments else config.portraitInstruments
        return stored?.copy(gaugeScale = hudScale(stored.gaugeScale)) ?: defaultProfile(config, landscape)
    }
    fun defaultProfile(config: HudConfig, landscape: Boolean): HudInstrumentProfile =
        HudInstrumentProfile(hudScale(config.fontScale),
            if (config.cockpitStyle == HudCockpitStyle.ARC_GAUGE) {
                if (landscape) HudPosition.LEFT else HudPosition.CENTER
            } else config.speedPosition)

    fun withProfile(config: HudConfig, landscape: Boolean, profile: HudInstrumentProfile?): HudConfig {
        val safe = profile?.copy(gaugeScale = hudScale(profile.gaugeScale))
        return if (landscape) config.copy(landscapeInstruments = safe) else config.copy(portraitInstruments = safe)
    }

    fun encodeProfile(p: HudInstrumentProfile): String =
        listOf("1", hudScale(p.gaugeScale).toString(), p.gaugePosition.name, p.focus.toString(), p.largeGuidance.toString()).joinToString("|")

    fun decodeProfile(value: String?): HudInstrumentProfile? {
        val fields = value?.split('|') ?: return null
        if (fields.size != 5 || fields[0] != "1") return null
        val scale = fields[1].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        val position = HudPosition.entries.firstOrNull { it.name == fields[2] } ?: return null
        val focus = fields[3].toBooleanStrictOrNull() ?: return null
        val large = fields[4].toBooleanStrictOrNull() ?: return null
        return HudInstrumentProfile(hudScale(scale), position, focus, large)
    }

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
