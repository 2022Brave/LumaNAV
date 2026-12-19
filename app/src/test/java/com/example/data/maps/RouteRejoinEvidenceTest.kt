package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test

class RouteRejoinEvidenceTest {
    @Test fun needsDistinctSustainedEvidence() {
        val evidence = RouteRejoinEvidence()
        assertFalse(evidence.observe(true, 1000))
        assertFalse(evidence.observe(true, 1000))
        assertFalse(evidence.observe(true, 1500))
        assertTrue(evidence.observe(true, 2000))
    }
    @Test fun badFixAndLongGapResetEvidence() {
        val evidence = RouteRejoinEvidence()
        assertFalse(evidence.observe(true, 1000))
        assertFalse(evidence.observe(false, 2000))
        assertFalse(evidence.observe(true, 3000))
        assertFalse(evidence.observe(true, 10000))
        assertTrue(evidence.observe(true, 11000))
    }

    @Test fun nearbyStoppedOrContraryFixCannotCancelPendingReroute() {
        val close = RouteMatch(8.0, 1200.0, .2, 1, headingErrorDegrees = 15.0)
        assertTrue(RouteRejoinEvidence.hasDirectionalMatch(close, 8f, 24))
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close, 8f, 0))
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close, 8f, null))
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close.copy(headingErrorDegrees = null), 8f, 24))
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close.copy(headingErrorDegrees = 100.0), 8f, 24))
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close.copy(distanceToRouteMeters = 25.0), 8f, 24))
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close, 25f, 24))
    }

    @Test fun ambiguousAlignedMatchIsNotRouteRejoinEvidence() {
        val close = RouteMatch(3.0, 400.0, .5, 2, headingErrorDegrees = 10.0, ambiguousProgress = true)
        assertFalse(RouteRejoinEvidence.hasDirectionalMatch(close, 8f, 30))
    }

}
