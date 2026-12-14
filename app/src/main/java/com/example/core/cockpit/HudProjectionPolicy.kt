package com.example.core.cockpit

import com.example.data.model.VehicleTelemetry

/** Projection preferences are bounded; warning decisions never use display calibration. */
internal object HudProjectionPolicy {
    fun brightness(value: Float): Float = if (value.isFinite()) value.coerceIn(0.05f, 1f) else 0.75f
    fun intensity(value: Float): Float = if (value.isFinite()) value.coerceIn(0.25f, 1f) else 0.85f
    fun canAdjust(t: VehicleTelemetry, now: Long): Boolean =
        t.isLiveGpsActive && !t.isLocationFallback && t.reliableSpeed && t.speedKmh == 0 &&
            t.speedFixElapsedMillis >= 0L && now - t.speedFixElapsedMillis in 0L..5_000L
    fun isOverspeed(t: VehicleTelemetry, thresholdKmh: Int): Boolean =
        t.isLiveGpsActive && !t.isLocationFallback && t.reliableSpeed &&
            thresholdKmh > 0 && t.speedKmh > thresholdKmh
    fun showMedia(enabled: Boolean, mirror: Boolean, available: Boolean): Boolean =
        enabled && !mirror && available
}
