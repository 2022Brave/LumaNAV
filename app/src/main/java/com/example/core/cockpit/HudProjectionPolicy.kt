package com.example.core.cockpit

import com.example.data.model.VehicleTelemetry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Projection preferences are bounded; warning decisions never use display calibration. */
internal object HudProjectionPolicy {
    fun brightness(value: Float): Float = if (value.isFinite()) value.coerceIn(0.05f, 1f) else 0.75f
    fun intensity(value: Float): Float = if (value.isFinite()) value.coerceIn(0.25f, 1f) else 0.85f
    fun scale(value: Float): Float = if (value.isFinite()) value.coerceIn(0.85f, 1f) else 1f
    fun tilt(value: Float): Float = if (value.isFinite()) value.coerceIn(-5f, 5f) else 0f
    fun offset(value: Float): Float = if (value.isFinite()) value.coerceIn(-0.08f, 0.08f) else 0f

    data class Geometry(val scale: Float, val x: Float, val y: Float, val tilt: Float)

    /** Fit the rotated rectangle within the actual viewport, then clamp translation to its free margins. */
    fun geometry(width: Float, height: Float, requestedScale: Float, requestedTilt: Float, x: Float, y: Float): Geometry {
        if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f)
            return Geometry(1f, 0f, 0f, 0f)
        val degrees = tilt(requestedTilt)
        val radians = degrees * Math.PI / 180.0
        val c = abs(cos(radians)).toFloat()
        val s = abs(sin(radians)).toFloat()
        val rotatedWidth = c * width + s * height
        val rotatedHeight = s * width + c * height
        val actual = minOf(scale(requestedScale), width / rotatedWidth, height / rotatedHeight)
        val freeX = ((width - rotatedWidth * actual) / 2f).coerceAtLeast(0f)
        val freeY = ((height - rotatedHeight * actual) / 2f).coerceAtLeast(0f)
        return Geometry(actual, (offset(x) * width).coerceIn(-freeX, freeX),
            (offset(y) * height).coerceIn(-freeY, freeY), degrees)
    }

    // Coordinates are optional parked context, not a permission to edit display preferences.
    fun canShowCoordinatesWhenParked(t: VehicleTelemetry, now: Long): Boolean =
        t.isLiveGpsActive && !t.isLocationFallback && t.reliableSpeed && t.speedKmh == 0 &&
            t.speedFixElapsedMillis >= 0L && now - t.speedFixElapsedMillis in 0L..5_000L
    fun isOverspeed(t: VehicleTelemetry, thresholdKmh: Int): Boolean =
        t.isLiveGpsActive && !t.isLocationFallback && t.reliableSpeed &&
            thresholdKmh > 0 && t.speedKmh > thresholdKmh
    fun showMedia(enabled: Boolean, mirror: Boolean, available: Boolean): Boolean =
        enabled && !mirror && available
}
