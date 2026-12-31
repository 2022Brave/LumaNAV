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

    @Test fun lateFailureCannotInvalidateReadyOrGuidingRoute() {
        val session = GoogleNavigationSession()
        val ticket = session.begin()!!
        assertTrue(session.routeReady(ticket))
        assertFalse(session.acceptsPreparation(ticket))
        assertFalse(session.fail(ticket))
        assertNull(session.begin())
        assertTrue(session.start())
        assertFalse(session.fail(ticket))
        assertEquals(GoogleNavigationSession.Phase.GUIDING, session.phase)
    }

    @Test fun timedOutRequestRejectsEveryCallbackBeforeRetry() {
        val session = GoogleNavigationSession()
        val ticket = session.begin()!!
        assertTrue(session.fail(ticket))
        assertFalse(session.accepts(ticket))
        assertFalse(session.fail(ticket))
        assertFalse(session.routeReady(ticket))
        assertFalse(session.start())
        assertNotNull(session.begin())
    }

    @Test fun recoveryInputRejectsExpiredFutureInvalidAndOversizeData() {
        val now = 1_800_000_000_000L
        val input = GoogleTripInput("Destination", 28.0, 77.0, true, false, false, now)
        assertTrue(input.isValid(now))
        assertTrue(input.copy(savedAt = now - GoogleTripInput.MAX_AGE_MS).isValid(now))
        assertFalse(input.copy(savedAt = now - GoogleTripInput.MAX_AGE_MS - 1).isValid(now))
        assertFalse(input.copy(savedAt = now + 1).isValid(now))
        assertFalse(input.copy(latitude = Double.NaN).isValid(now))
        assertFalse(input.copy(title = "x".repeat(513)).isValid(now))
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
            assertTrue(GoogleNavigationLease.active.value)
            assertFalse(GoogleNavigationLease.acquire(current))
            GoogleNavigationLease.release(previous)
            assertFalse(GoogleNavigationLease.active.value)
            assertTrue(GoogleNavigationLease.acquire(current))
            GoogleNavigationLease.release(previous)
            assertTrue(GoogleNavigationLease.owns(current))
            assertTrue(GoogleNavigationLease.active.value)
        } finally {
            GoogleNavigationLease.release(previous)
            GoogleNavigationLease.release(current)
        }
    }
}
