package com.example.navigation.google

import org.junit.Assert.*
import org.junit.Test

class GoogleNavigationSessionTest {
    @Test fun stoppedRouteCannotBecomeReadyFromLateCallback() {
        val session = GoogleNavigationSession()
        val ticket = session.begin()!!
        session.stop()
        assertFalse(session.routeReady(ticket))
        assertFalse(session.start())
        assertEquals(GoogleNavigationSession.Phase.STOPPED, session.phase)
    }

    @Test fun retryRejectsEarlierRouteAndRequiresExplicitStart() {
        val session = GoogleNavigationSession()
        val old = session.begin()!!
        assertTrue(session.fail(old))
        val current = session.begin()!!
        assertFalse(session.routeReady(old))
        assertFalse(session.fail(old))
        assertTrue(session.routeReady(current))
        assertEquals(GoogleNavigationSession.Phase.READY, session.phase)
        assertTrue(session.start())
        assertFalse(session.start())
        assertNull(session.begin())
    }

    @Test fun closeInvalidatesEveryPendingCallbackAndCannotReopen() {
        val session = GoogleNavigationSession()
        val ticket = session.begin()!!
        session.close()
        assertFalse(session.accepts(ticket))
        assertFalse(session.routeReady(ticket))
        assertFalse(session.fail(ticket))
        assertNull(session.begin())
        session.stop()
        assertEquals(GoogleNavigationSession.Phase.CLOSED, session.phase)
    }

    @Test fun arrivalOnlyAppliesToRunningGuidanceAndCannotStartAgain() {
        val session = GoogleNavigationSession()
        assertFalse(session.arrive())
        val ticket = session.begin()!!
        assertFalse(session.arrive())
        assertTrue(session.routeReady(ticket))
        assertFalse(session.arrive())
        assertTrue(session.start())
        assertTrue(session.arrive())
        assertFalse(session.start())
        assertFalse(session.fail(ticket))
    }

    @Test fun duplicatePreparationCannotDispatchAnotherRouteRequest() {
        val session = GoogleNavigationSession()
        assertNotNull(session.begin())
        assertNull(session.begin())
    }

    @Test fun rejectMissingNonFiniteAndOutOfRangeCoordinates() {
        assertFalse(GoogleNavigationSession.validDestination(null, 77.0))
        assertFalse(GoogleNavigationSession.validDestination(28.0, null))
        assertFalse(GoogleNavigationSession.validDestination(Double.NaN, 77.0))
        assertFalse(GoogleNavigationSession.validDestination(28.0, Double.POSITIVE_INFINITY))
        assertFalse(GoogleNavigationSession.validDestination(90.01, 77.0))
        assertFalse(GoogleNavigationSession.validDestination(28.0, -180.01))
        assertTrue(GoogleNavigationSession.validDestination(0.0, 0.0))
        assertTrue(GoogleNavigationSession.validDestination(28.5355, 77.3910))
    }

    @Test fun previousScreenCannotReleaseNewSingletonOwner() {
        val previous = Any()
        val current = Any()
        try {
            assertTrue(GoogleNavigationLease.acquire(previous))
            assertFalse(GoogleNavigationLease.acquire(current))
            GoogleNavigationLease.release(previous)
            assertTrue(GoogleNavigationLease.acquire(current))
            GoogleNavigationLease.release(previous)
            assertTrue(GoogleNavigationLease.owns(current))
        } finally {
            GoogleNavigationLease.release(previous)
            GoogleNavigationLease.release(current)
        }
    }
}
