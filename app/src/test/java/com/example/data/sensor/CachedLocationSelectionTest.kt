package com.example.data.sensor

import android.location.Location
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CachedLocationSelectionTest {
    private fun location(elapsed: Long, wall: Long, accuracy: Float = 15f) = Location("gps").apply {
        latitude = 28.6; longitude = 77.3
        elapsedRealtimeNanos = elapsed * 1_000_000L
        time = wall
        this.accuracy = accuracy
    }

    @Test fun elapsedTimeWinsOverChangedWallClock() {
        val old = location(1000, 900000)
        val newer = location(2000, 100)
        assertSame(newer, selectUsableCachedLocation(listOf(old, newer), 3000))
    }

    @Test fun invalidNewestOrFutureFixDoesNotHideUsableCache() {
        val usable = location(1000, 1000)
        val poor = location(2000, 2000, 500f)
        val future = location(5000, 5000)
        assertSame(usable, selectUsableCachedLocation(listOf(poor, future, usable), 3000))
        assertNull(selectUsableCachedLocation(listOf(poor, future), 3000))
    }
}
