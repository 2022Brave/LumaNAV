package com.example.navigation.google

/** These are device GPS observations, not the SDK's road-matched location. */
internal object GpsValidationPolicy {
    fun isFresh(fixMillis: Long, nowMillis: Long): Boolean =
        fixMillis > 0 && nowMillis >= fixMillis && nowMillis - fixMillis <= 10_000L

    fun accept(latitude: Double, longitude: Double, mock: Boolean,
               fixMillis: Long, nowMillis: Long, previousMillis: Long?): Boolean =
        !mock && GoogleNavigationSession.validDestination(latitude, longitude) &&
            isFresh(fixMillis, nowMillis) && (previousMillis == null || fixMillis >= previousMillis)

    fun accuracy(value: Float?): Float? = value?.takeIf { it.isFinite() && it >= 0f }
}
