package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test

class NavigationProgressTrackerTest {
    @Test fun closelySpacedTurnsDoNotWaitPastNextJunction() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(
            RouteManeuver(100.0, "A", "Turn left"), RouteManeuver(112.0, "B", "Turn right")))
        val result = tracker.update(RouteMatch(1.0, 894.0, 0.106, 1), 5f, 894.0, 1000L)
        assertEquals("Turn right", result?.maneuver?.instruction)
    }

    private fun match(f: Double, offset: Double = 0.0) = RouteMatch(offset, 1000.0 * (1 - f), f, 0)
    @Test fun advancesManeuversAndRejectsLoopJump() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(RouteManeuver(100.0,"A","Turn left"), RouteManeuver(400.0,"B","Turn right")))
        assertEquals("Turn left", tracker.update(match(.05), 8f, 950.0, 1000L)?.maneuver?.instruction)
        assertNull(tracker.update(match(.9), 8f, 100.0, 2000L))
        assertEquals("Turn right", tracker.update(match(.13), 8f, 870.0, 3000L)?.maneuver?.instruction)
        assertNull(tracker.update(match(.01), 8f, 990.0, 4000L))
    }
    @Test fun arrivalRequiresSeveralAccurateFixes() {
        val tracker = NavigationProgressTracker(100.0, 1, emptyList())
        assertFalse(tracker.update(match(.99), 8f, 8.0, 1000L)!!.arrived)
        assertFalse(tracker.update(match(.99), 8f, 8.0, 3000L)!!.arrived)
        assertTrue(tracker.update(match(.99), 8f, 8.0, 5000L)!!.arrived)
    }
    @Test fun arrivalRequiresConsecutiveFixesEvenAfterAnOutage() {
        val tracker = NavigationProgressTracker(100.0, 1, emptyList())
        assertFalse(tracker.update(match(.99), 8f, 8.0, 1000L)!!.arrived)
        assertFalse(tracker.update(match(.99), 8f, 8.0, 3000L)!!.arrived)
        assertFalse(tracker.update(match(.99), 8f, 8.0, 20_000L)!!.arrived)
        assertFalse(tracker.update(match(.99), 8f, 8.0, 22_000L)!!.arrived)
        assertTrue(tracker.update(match(.99), 8f, 8.0, 24_000L)!!.arrived)
    }
    @Test fun duplicatedOrDelayedSamplesCannotCountAsNewArrivalEvidence() {
        val tracker = NavigationProgressTracker(100.0, 1, emptyList())
        assertFalse(tracker.update(match(.99), 8f, 8.0, 1000L)!!.arrived)
        assertNull(tracker.update(match(.99), 8f, 8.0, 1000L))
        assertFalse(tracker.update(match(.99), 8f, 8.0, 3000L)!!.arrived)
        assertNull(tracker.update(match(.99), 8f, 8.0, 2000L))
        assertTrue(tracker.update(match(.99), 8f, 8.0, 5000L)!!.arrived)
    }

    @Test fun routeResponseLatencyAllowsPlausibleInitialProgress() {
        val tracker = NavigationProgressTracker(1000.0, 10, emptyList(), 1000L)
        assertNotNull(tracker.update(match(.4), 8f, 600.0, 6000L))
    }
    @Test fun contraryHeadingDoesNotAdvanceOrCountArrival() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(RouteManeuver(150.0,"A","Turn left")))
        assertNotNull(tracker.update(match(.05), 8f, 950.0, 1000L))
        assertEquals(100.0, tracker.distanceToCurrentManeuver()!!, .01)
        assertNull(tracker.update(match(.19), 8f, 810.0, 2000L, directionConflict = true))
        assertEquals(.05, tracker.progressFraction, .001)
        assertEquals("Turn left", tracker.update(match(.06), 8f, 940.0, 3000L)?.maneuver?.instruction)
    }
    @Test fun rejectedFixCannotBecomeNewEvidenceOnDuplicateDelivery() {
        val tracker = NavigationProgressTracker(1000.0,10,emptyList())
        assertNotNull(tracker.update(match(.05),8f,950.0,1000L))
        assertNull(tracker.update(match(.9),8f,100.0,2000L))
        assertFalse(tracker.isNewObservation(2000L))
        assertNull(tracker.update(match(.08),8f,920.0,2000L))
        assertNotNull(tracker.update(match(.08),8f,920.0,3000L))
    }
    @Test fun completedFinalTurnNoLongerDisplayed() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(RouteManeuver(100.0,"A","Turn left")))
        assertNull(tracker.update(match(.13), 8f, 870.0, 1000L)!!.maneuver)
    }
    @Test fun invalidGeometryAndEndpointCannotAdvanceOrArrive() {
        val tracker = NavigationProgressTracker(100.0, 1, emptyList())
        assertNull(tracker.update(match(1.2), 8f, 5.0, 1000L))
        assertNull(tracker.update(match(.99, -1.0), 8f, 5.0, 2000L))
        assertFalse(tracker.update(match(.99), 8f, -1.0, 3000L)!!.arrived)
        assertFalse(tracker.update(match(.99), 8f, -1.0, 5000L)!!.arrived)
        assertFalse(tracker.update(match(.99), 8f, -1.0, 7000L)!!.arrived)
    }
    @Test fun poorFixAndOffRouteCannotAdvance() {
        val tracker = NavigationProgressTracker(1000.0, 10, emptyList())
        assertNull(tracker.update(match(.1), null, 900.0, 1000L))
        assertNull(tracker.update(match(.1, 100.0), 8f, 900.0, 2000L))
        assertFalse(isTrustedNavigationFix(true, 12_000L, 5f))
        assertFalse(isTrustedNavigationFix(false, 0L, 5f))
    }

    @Test fun trafficLightBeforeLastTurnCannotFinishJourney() {
        val tracker = NavigationProgressTracker(100.0, 1, listOf(RouteManeuver(85.0, "B", "Turn left")))
        for (t in listOf(1000L, 3000L, 5000L))
            assertFalse(tracker.update(match(.72), 6f, 22.0, t)!!.arrived)
    }

    @Test fun passingPinAtSpeedDoesNotCountTowardStoppedArrival() {
        val tracker = NavigationProgressTracker(100.0, 1, emptyList())
        for (t in listOf(1000L, 3000L, 5000L))
            assertFalse(tracker.update(match(.95), 6f, 5.0, t, speedKmh = 42)!!.arrived)
        assertFalse(tracker.update(match(.98), 6f, 2.0, 6000L, speedKmh = 0)!!.arrived)
        assertFalse(tracker.update(match(.98), 6f, 2.0, 8000L, speedKmh = 0)!!.arrived)
        assertTrue(tracker.update(match(.98), 6f, 2.0, 10000L, speedKmh = 0)!!.arrived)
    }

    @Test fun stoppedFixesCannotJumpToNearbyLaterLegOrRatchetForward() {
        val t = NavigationProgressTracker(1000.0, 10, listOf(RouteManeuver(100.0, "A", "Turn left")))
        assertNotNull(t.update(match(.05), 5f, 950.0, 1000L, speedKmh = 0))
        assertTrue(t.matchWindow(2000L, 0, 5f).endInclusive < .11)
        assertNull(t.update(match(.19), 5f, 810.0, 2000L, speedKmh = 0))
        assertEquals(.05, t.progressFraction, .0001)
        assertNotNull(t.update(match(.07), 5f, 930.0, 3000L, speedKmh = 0))
        assertNotNull(t.update(match(.08), 5f, 920.0, 4000L, speedKmh = 0))
        assertEquals(.05, t.progressFraction, .0001)
        assertNotNull(t.update(match(.09), 5f, 910.0, 5000L, speedKmh = 36))
        assertEquals(.09, t.progressFraction, .0001)
    }

    @Test fun longGpsOutageRetainsRecoveryWindow() {
        val t = NavigationProgressTracker(1000.0, 10, emptyList())
        assertNotNull(t.update(match(.05), 8f, 950.0, 1000L, speedKmh = 60))
        assertNotNull(t.update(match(.40), 8f, 600.0, 25000L, speedKmh = 30))
    }

    @Test fun ambiguousProgressDoesNotAdvanceOrAccumulateArrival() {
        val tracker = NavigationProgressTracker(100.0, 1, emptyList())
        assertFalse(tracker.update(match(.8), 8f, 20.0, 1000L, speedKmh = 5)!!.arrived)
        assertNull(tracker.update(match(.98).copy(ambiguousProgress = true), 8f, 2.0, 3000L, speedKmh = 5))
        assertEquals(.8, tracker.progressFraction, .001)
        assertFalse(tracker.update(match(.98), 8f, 2.0, 5000L, speedKmh = 5)!!.arrived)
        assertFalse(tracker.update(match(.98), 8f, 2.0, 7000L, speedKmh = 5)!!.arrived)
        assertTrue(tracker.update(match(.98), 8f, 2.0, 9000L, speedKmh = 5)!!.arrived)
    }

    @Test fun directionClearanceAccountsForObservedJunctionAfterGpsGap() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(RouteManeuver(150.0, "A", "Turn left")))
        assertNotNull(tracker.update(match(.05), 5f, 950.0, 1000L))
        assertEquals(100.0, tracker.distanceToCurrentManeuver()!!, .01)
        assertEquals(10.0, tracker.directionClearanceMeters(match(.14))!!, .01)
        assertFalse(RouteDirectionEvidence.contradicts(match(.14).copy(
            headingErrorDegrees = 170.0, distanceFromSegmentEndMeters = 25.0),
            5f, 35, tracker.directionClearanceMeters(match(.14))))
    }

    @Test fun directionEvidenceRemainsAvailableAfterFinalManeuver() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(RouteManeuver(100.0, "A", "Turn left")))
        assertNotNull(tracker.update(match(.15), 5f, 850.0, 1000L))
        assertNotNull(tracker.update(match(.4), 5f, 600.0, 6000L))
        assertNull(tracker.distanceToCurrentManeuver())
        val reverse = match(.40).copy(headingErrorDegrees = 170.0, distanceFromSegmentEndMeters = 25.0)
        assertEquals(300.0, tracker.directionClearanceMeters(reverse)!!, .01)
        assertTrue(RouteDirectionEvidence.contradicts(reverse, 5f, 35,
            tracker.directionClearanceMeters(reverse)))
        assertEquals(10.0, tracker.directionClearanceMeters(match(.99))!!, .01)
    }

}
