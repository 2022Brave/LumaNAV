package com.example.core.cockpit

import com.example.data.model.VehicleTelemetry
import org.junit.Assert.*
import org.junit.Test

class HudProjectionPolicyTest {
    @Test fun preferencesRejectNonFiniteAndClampRanges() {
        assertEquals(0.75f, HudProjectionPolicy.brightness(Float.NaN), 0f)
        assertEquals(0.05f, HudProjectionPolicy.brightness(-1f), 0f)
        assertEquals(1f, HudProjectionPolicy.brightness(2f), 0f)
        assertEquals(0.85f, HudProjectionPolicy.intensity(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0.25f, HudProjectionPolicy.intensity(0f), 0f)
        assertEquals(1f, HudProjectionPolicy.intensity(2f), 0f)
    }

    @Test fun mirrorAlwaysHidesMedia() {
        assertTrue(HudProjectionPolicy.showMedia(true, false, true))
        assertFalse(HudProjectionPolicy.showMedia(true, true, true))
        assertFalse(HudProjectionPolicy.showMedia(false, false, true))
        assertFalse(HudProjectionPolicy.showMedia(true, false, false))
    }

    @Test fun overspeedUsesTrustedUnadjustedGpsAndUserThreshold() {
        val live = VehicleTelemetry().copy(isLiveGpsActive = true, isLocationFallback = false, reliableSpeed = true, speedKmh = 50)
        assertFalse(HudProjectionPolicy.isOverspeed(live, 50))
        assertTrue(HudProjectionPolicy.isOverspeed(live.copy(speedKmh = 51), 50))
        assertFalse(HudProjectionPolicy.isOverspeed(live.copy(speedKmh = 51, isLocationFallback = true), 50))
        assertFalse(HudProjectionPolicy.isOverspeed(live.copy(speedKmh = 51, reliableSpeed = false), 50))
        assertFalse(HudProjectionPolicy.isOverspeed(live, 0))
    }

    @Test fun projectionEditingRequiresFreshTrustedStationaryFix() {
        val stopped = VehicleTelemetry().copy(isLiveGpsActive = true, isLocationFallback = false, reliableSpeed = true, speedKmh = 0, speedFixElapsedMillis = 1000L)
        assertTrue(HudProjectionPolicy.canAdjust(stopped, 6000L))
        assertFalse(HudProjectionPolicy.canAdjust(stopped, 6001L))
        assertFalse(HudProjectionPolicy.canAdjust(stopped, 999L))
        assertFalse(HudProjectionPolicy.canAdjust(stopped.copy(speedKmh = 1), 2000L))
        assertFalse(HudProjectionPolicy.canAdjust(stopped.copy(reliableSpeed = false), 2000L))
        assertFalse(HudProjectionPolicy.canAdjust(stopped.copy(isLocationFallback = true), 2000L))
    }
}
