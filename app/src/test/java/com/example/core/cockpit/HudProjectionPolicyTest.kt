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

    @Test fun geometryRejectsInvalidPreferencesAndViewport() {
        assertEquals(1f, HudProjectionPolicy.scale(Float.NaN), 0f)
        assertEquals(0.85f, HudProjectionPolicy.scale(0f), 0f)
        assertEquals(5f, HudProjectionPolicy.tilt(90f), 0f)
        assertEquals(0f, HudProjectionPolicy.offset(Float.NaN), 0f)
        assertEquals(HudProjectionPolicy.Geometry(1f, 0f, 0f, 0f),
            HudProjectionPolicy.geometry(0f, 100f, 0.9f, 3f, 0.08f, 0.08f))
    }

    @Test fun defaultGeometryIsIdentityAndTranslationCannotClipContent() {
        assertEquals(HudProjectionPolicy.Geometry(1f, 0f, 0f, 0f),
            HudProjectionPolicy.geometry(800f, 360f, 1f, 0f, 0f, 0f))
        val g = HudProjectionPolicy.geometry(800f, 360f, 0.9f, 0f, 0.08f, -0.08f)
        assertEquals(40f, g.x, 0.01f)
        assertEquals(-18f, g.y, 0.01f)
    }

    @Test fun tiltedProjectionFitsPortraitAndShortLandscape() {
        for ((w, h) in listOf(360f to 800f, 1000f to 300f, 1280f to 800f)) {
            for (angle in listOf(-5f, 5f)) {
                val g = HudProjectionPolicy.geometry(w, h, 1f, angle, 0.08f, -0.08f)
                val r = angle * Math.PI / 180.0
                val c = kotlin.math.abs(kotlin.math.cos(r))
                val s = kotlin.math.abs(kotlin.math.sin(r))
                assertTrue((c * w + s * h) * g.scale + 2 * kotlin.math.abs(g.x) <= w + 0.01)
                assertTrue((s * w + c * h) * g.scale + 2 * kotlin.math.abs(g.y) <= h + 0.01)
            }
        }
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

    @Test fun displayGeometryDoesNotRequireVehicleTelemetry() {
        val g = HudProjectionPolicy.geometry(360f, 800f, .9f, 3f, .04f, -.04f)
        assertTrue(g.scale > 0f)
        assertEquals(3f, g.tilt, 0.01f)
    }

    @Test fun optionalCoordinatesRequireFreshTrustedStationaryFix() {
        val stopped = VehicleTelemetry().copy(isLiveGpsActive = true, isLocationFallback = false, reliableSpeed = true, speedKmh = 0, speedFixElapsedMillis = 1000L)
        assertTrue(HudProjectionPolicy.canShowCoordinatesWhenParked(stopped, 6000L))
        assertFalse(HudProjectionPolicy.canShowCoordinatesWhenParked(stopped, 6001L))
        assertFalse(HudProjectionPolicy.canShowCoordinatesWhenParked(stopped, 999L))
        assertFalse(HudProjectionPolicy.canShowCoordinatesWhenParked(stopped.copy(speedKmh = 1), 2000L))
        assertFalse(HudProjectionPolicy.canShowCoordinatesWhenParked(stopped.copy(reliableSpeed = false), 2000L))
        assertFalse(HudProjectionPolicy.canShowCoordinatesWhenParked(stopped.copy(isLocationFallback = true), 2000L))
    }
}
