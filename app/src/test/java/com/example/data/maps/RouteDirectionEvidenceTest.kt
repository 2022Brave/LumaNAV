package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test

class RouteDirectionEvidenceTest {
    private val match = RouteMatch(4.0, 500.0, .5, 2, 170.0, 30.0)
    @Test fun strongDirectionConflictRequiresThreeIndependentFixes() {
        assertTrue(RouteDirectionEvidence.contradicts(match, 5f, 35, 100.0))
        val guard = OffRouteGuard()
        for (time in listOf(1000L, 2000L))
            assertFalse(guard.shouldReroute(4.0, 5f, time, progressMismatch = true))
        assertTrue(guard.shouldReroute(4.0, 5f, 3000L, progressMismatch = true))
    }
    @Test fun uncertainDirectionAndJunctionsCannotTriggerConflict() {
        assertFalse(RouteDirectionEvidence.contradicts(match, 5f, 35, 20.0))
        assertFalse(RouteDirectionEvidence.contradicts(match.copy(ambiguousProgress = true), 5f, 35, 100.0))
        assertFalse(RouteDirectionEvidence.contradicts(match, 5f, 35, null))
        assertFalse(RouteDirectionEvidence.contradicts(match, 20f, 35, 100.0))
        assertFalse(RouteDirectionEvidence.contradicts(match, 5f, 5, 100.0))
        assertFalse(RouteDirectionEvidence.contradicts(match.copy(distanceFromSegmentEndMeters = 5.0), 5f, 35, 100.0))
        assertFalse(RouteDirectionEvidence.contradicts(match.copy(headingErrorDegrees = 15.0), 5f, 35, 100.0))
    }
}
