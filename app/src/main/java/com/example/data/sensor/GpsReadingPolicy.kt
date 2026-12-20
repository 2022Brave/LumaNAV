package com.example.data.sensor

import kotlin.math.roundToInt

/**
 * Small, deterministic GPS quality and heading policies shared by the location pipeline.
 * Location age and accuracy are kept explicit so stale fixes are never presented as live.
 */
internal enum class GpsRecoveryAction { NONE, RESTART_CONTINUOUS, REQUEST_FRESH_FIX }

object GpsReadingPolicy {
    const val MAX_ACCURACY_METERS = 250f
    const val MAX_LAST_KNOWN_AGE_MILLIS = 30 * 60 * 1000L
    const val MAX_LIVE_FIX_AGE_MILLIS = 2 * 60 * 1000L
    const val LIVE_FIX_FRESHNESS_MILLIS = 10_000L
    private const val MIN_BEARING_SPEED_KMH = 5

    fun isAcceptableFix(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        ageMillis: Long,
        isLastKnown: Boolean
    ): Boolean {
        if (!latitude.isFinite() || latitude !in -90.0..90.0) return false
        if (!longitude.isFinite() || longitude !in -180.0..180.0) return false
        if (latitude == 0.0 && longitude == 0.0) return false
        if (ageMillis < 0L) return false
        val maxAge = if (isLastKnown) MAX_LAST_KNOWN_AGE_MILLIS else MAX_LIVE_FIX_AGE_MILLIS
        if (ageMillis > maxAge) return false
        return accuracyMeters == null ||
            (accuracyMeters.isFinite() && accuracyMeters >= 0f && accuracyMeters <= MAX_ACCURACY_METERS)
    }

    /** Position accuracy does not establish whether the speed sample is reliable. */
    fun isReliableSpeed(hasSpeed: Boolean, speedKmh: Float, accuracy: Float?, speedAccuracy: Float?): Boolean =
        hasSpeed && speedKmh.isFinite() && speedKmh >= 0f &&
            accuracy != null && accuracy.isFinite() &&
            (accuracy in 0f..20f ||
                (accuracy in 20f..35f && speedAccuracy != null && speedAccuracy.isFinite() &&
                    speedAccuracy in 0f..0.35f && (speedKmh == 0f || speedKmh > speedAccuracy * 3.6f * 2f)) ||
                (accuracy in 20f..100f && speedKmh >= 1f &&
                    speedAccuracy != null && speedAccuracy.isFinite() && speedAccuracy in 0f..1.5f &&
                    speedKmh > speedAccuracy * 3.6f * 2f)) &&
            (speedAccuracy == null || (speedAccuracy.isFinite() && speedAccuracy >= 0f &&
                (speedAccuracy <= 2.5f || (accuracy in 0f..20f && speedAccuracy <= 4f &&
                    speedKmh > speedAccuracy * 3.6f * 3f)))) &&
            // An uncertain crawl reading is not evidence of motion or a confirmed stop.
            // Preserve exact measured zero and slow movement backed by precise speed accuracy.
            (speedKmh == 0f || speedKmh > 3f ||
                (speedAccuracy != null && speedAccuracy * 3.6f < speedKmh))

    /** Missing vendor bearing uncertainty is allowed; reported poor uncertainty is not. */
    fun isReliableBearing(hasBearing: Boolean, degrees: Float, accuracyDegrees: Float?): Boolean =
        hasBearing && degrees.isFinite() && degrees in 0f..360f &&
            (accuracyDegrees == null || (accuracyDegrees.isFinite() && accuracyDegrees in 0f..45f))

    /** A bounded fresh-fix request supplements, never replaces, continuous GNSS updates. */
    fun shouldRequestRecovery(now: Long, lastTrusted: Long?, lastRequest: Long?): Boolean =
        now >= 0L && (lastTrusted == null || now - lastTrusted >= 20_000L) &&
            (lastRequest == null || now - lastRequest >= 30_000L)

    fun needsRecovery(now: Long, lastTrustedPosition: Long?, lastReliableSpeed: Long?, lastRequest: Long?): Boolean =
        shouldRequestRecovery(now, lastTrustedPosition, lastRequest) ||
            shouldRequestRecovery(now, lastReliableSpeed, lastRequest)

    /** On API <30, missing speed alone is not a reason to disrupt healthy
     * continuous position updates (some vendor GNSS chipsets omit speed). */
    internal fun recoveryAction(sdk: Int, now: Long, lastTrustedPosition: Long?, lastReliableSpeed: Long?,
        lastRequest: Long?, gpsEnabled: Boolean, fineGranted: Boolean): GpsRecoveryAction {
        if (!gpsEnabled || !fineGranted) return GpsRecoveryAction.NONE
        return when {
            sdk >= 30 && needsRecovery(now, lastTrustedPosition, lastReliableSpeed, lastRequest) ->
                GpsRecoveryAction.REQUEST_FRESH_FIX
            sdk < 30 && shouldRequestRecovery(now, lastTrustedPosition, lastRequest) ->
                GpsRecoveryAction.RESTART_CONTINUOUS
            else -> GpsRecoveryAction.NONE
        }
    }

    /** An accepted positive reading must never round into parked evidence. */
    fun displaySpeed(measuredKmh: Float): Int =
        if (!measuredKmh.isFinite() || measuredKmh <= 0f) 0 else measuredKmh.roundToInt().coerceAtLeast(1)

    /** Network positions must not interrupt a recent satellite fix. */
    fun shouldAcceptNetworkFallback(lastSatelliteFix: Long?, now: Long): Boolean =
        lastSatelliteFix == null || hasLiveFixExpired(lastSatelliteFix, now)

    fun shouldResetSpeedSamples(previousFix: Long, currentFix: Long): Boolean =
        previousFix < 0L || currentFix - previousFix !in 1L..5_000L

    fun isFreshLiveFix(isLastKnown: Boolean, ageMillis: Long): Boolean =
        !isLastKnown && ageMillis in 0..LIVE_FIX_FRESHNESS_MILLIS

    fun hasLiveFixExpired(fixElapsedMillis: Long, nowElapsedMillis: Long): Boolean =
        !isFreshLiveFix(false, nowElapsedMillis - fixElapsedMillis)

    fun stabilizedHeading(previousDegrees: Int, targetDegrees: Int, speedKmh: Int): Int {
        val previous = normalizeBearing(previousDegrees.toFloat())
        if (speedKmh < MIN_BEARING_SPEED_KMH) return previous.roundToInt() % 360
        val target = normalizeBearing(targetDegrees.toFloat())
        val shortestDelta = ((target - previous + 540f) % 360f) - 180f
        val response = if (kotlin.math.abs(shortestDelta) >= 45f) 0.65f else 0.28f
        return normalizeBearing(previous + shortestDelta * response).roundToInt() % 360
    }

    private fun normalizeBearing(value: Float): Float = ((value % 360f) + 360f) % 360f
}
