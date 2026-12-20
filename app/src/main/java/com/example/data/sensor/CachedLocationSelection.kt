package com.example.data.sensor

import android.location.Location

/** Rank by monotonic sample age, not wall clock; an invalid newest cache
 * entry must not suppress a usable older position. Every result is fallback. */
internal fun selectUsableCachedLocation(candidates: List<Location>, nowElapsed: Long): Location? =
    candidates.filter { location ->
        GpsReadingPolicy.isAcceptableFix(
            location.latitude, location.longitude,
            location.accuracy.takeIf { location.hasAccuracy() },
            nowElapsed - location.elapsedRealtimeNanos / 1_000_000L,
            isLastKnown = true
        )
    }.maxByOrNull { it.elapsedRealtimeNanos }
