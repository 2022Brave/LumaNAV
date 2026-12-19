package com.example.data.maps

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OffRouteGuardTest {

    @Test fun wrongTurnOnAccurateFixesReroutesBeforeFiftyFiveMeters() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(34.0, 8f, 1000L))
        assertFalse(guard.shouldReroute(39.0, 8f, 2000L))
        assertTrue(guard.shouldReroute(44.0, 8f, 3000L))
    }

    @Test fun sustainedProgressRejectionClosesDistanceThresholdGap() {
        val guard = OffRouteGuard()
        // Progress threshold at 35 m accuracy is 52.5 m; geometric reroute
        // threshold is 75 m. Rejected progress must count even in this gap.
        assertFalse(guard.shouldReroute(60.0,35f,1000L,true))
        assertFalse(guard.shouldReroute(60.0,35f,2000L,true))
        assertTrue(guard.shouldReroute(60.0,35f,3000L,true))
    }
    @Test fun ordinaryTenMeterParallelRoadDriftDoesNotReroute() {
        val guard = OffRouteGuard()
        repeat(5) { assertFalse(guard.shouldReroute(10.0, 8f, 1000L + it * 1000L)) }
    }

    @Test
    fun requiresThreeAccurateOffRouteFixes() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(180.0, 20f, 1_000L))
        assertFalse(guard.shouldReroute(180.0, 20f, 2_500L))
        assertTrue(guard.shouldReroute(180.0, 20f, 4_000L))
    }

    @Test
    fun ignoresSingleGpsJumpAndPoorAccuracy() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(500.0, 20f, 1_000L))
        assertFalse(guard.shouldReroute(500.0, 180f, 2_000L))
        assertFalse(guard.shouldReroute(500.0, 20f, 3_000L))
        assertFalse(guard.shouldReroute(500.0, 20f, 4_000L))
        assertTrue(guard.shouldReroute(500.0, 20f, 5_000L))
    }

    @Test fun progressMismatchRequiresDistinctObservationsAndNewJourneyResetsCooldown() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(2.0, 10f, 1000L, true))
        assertFalse(guard.shouldReroute(2.0, 10f, 1000L, true))
        assertFalse(guard.shouldReroute(2.0, 10f, 2000L, true))
        assertTrue(guard.shouldReroute(2.0, 10f, 3000L, true))
        guard.resetForNewJourney()
        assertFalse(guard.shouldReroute(200.0, 10f, 4000L))
        assertFalse(guard.shouldReroute(200.0, 10f, 5000L))
        assertTrue(guard.shouldReroute(200.0, 10f, 6000L))
    }

    @Test fun burstOfCallbacksIsNotSustainedOffRouteEvidence() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(200.0, 8f, 1000L))
        assertFalse(guard.shouldReroute(200.0, 8f, 1010L))
        assertFalse(guard.shouldReroute(200.0, 8f, 1020L))
        assertTrue(guard.shouldReroute(200.0, 8f, 2600L))
    }
    @Test fun preciseFixesAndEvidenceCannotMix() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(60.0, 8f, 1000L))
        assertFalse(guard.shouldReroute(60.0, 8f, 2000L))
        assertFalse(guard.shouldReroute(2.0, 8f, 3000L, true))
        assertFalse(guard.shouldReroute(2.0, 8f, 4000L, true))
        assertTrue(guard.shouldReroute(2.0, 8f, 5000L, true))
    }

    @Test
    fun enforcesCooldownAndResetsWhenBackOnRoute() {
        val guard = OffRouteGuard()
        assertFalse(guard.shouldReroute(200.0, 15f, 1_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 2_000L))
        assertTrue(guard.shouldReroute(200.0, 15f, 3_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 4_000L))
        assertFalse(guard.shouldReroute(20.0, 15f, 5_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 6_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 7_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 8_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 50_000L))
        assertFalse(guard.shouldReroute(200.0, 15f, 51_000L))
        assertTrue(guard.shouldReroute(200.0, 15f, 52_000L))
    }

    @Test fun uncertaintyAloneDoesNotTriggerRerouteButActualSeparationStillDoes() {
        val guard = OffRouteGuard()
        for (time in listOf(1000L, 2000L, 3000L, 4000L)) {
            assertFalse(guard.shouldReroute(3.0, 8f, time, progressMismatch = true, positionAmbiguous = true))
        }
        assertFalse(guard.shouldReroute(40.0, 8f, 5000L, progressMismatch = true))
        assertFalse(guard.shouldReroute(40.0, 8f, 6000L, progressMismatch = true))
        assertTrue(guard.shouldReroute(40.0, 8f, 7000L, progressMismatch = true))
    }

}
