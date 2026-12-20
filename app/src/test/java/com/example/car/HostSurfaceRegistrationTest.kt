package com.example.car

import org.junit.Assert.*
import org.junit.Test

class HostSurfaceRegistrationTest {
    @Test fun failedRegistrationRetriesOnlyWhileVisibleAndAfterBackoff() {
        val registration = HostSurfaceRegistration()
        assertNull(registration.begin(1000L))
        registration.start()
        val first = registration.begin(1000L)!!
        assertTrue(registration.accepts(first))
        assertNull(registration.begin(1100L))
        registration.failed(first)
        assertFalse(registration.registered)
        assertFalse(registration.accepts(first))
        assertNull(registration.begin(5999L))
        val replacement = registration.begin(6000L)!!
        assertNotEquals(first, replacement)
        registration.failed(first)
        assertTrue(registration.accepts(replacement))
        assertTrue(registration.registered)
    }

    @Test fun delayedCallbacksCannotAcquireOrDestroyTheNextVisibleSession() {
        val registration = HostSurfaceRegistration()
        registration.start()
        val first = registration.begin(1000L)!!
        assertTrue(registration.stop())
        assertFalse(registration.stop())
        assertFalse(registration.accepts(first))
        assertNull(registration.begin(8000L))
        registration.start()
        val next = registration.begin(8100L)!!
        assertFalse(registration.accepts(first))
        assertTrue(registration.accepts(next))
        registration.failed(first)
        assertTrue(registration.accepts(next))
    }

    @Test fun stopDetachesEvenIfTheRemoteRegistrationFailed() {
        val registration = HostSurfaceRegistration()
        registration.start()
        registration.failed(registration.begin(100L)!!)
        assertTrue(registration.stop())
        assertNull(registration.begin(6000L))
    }
}
