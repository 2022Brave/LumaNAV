package com.example.core.cockpit

import org.junit.Assert.*
import org.junit.Test

class DriveImmersionPolicyTest {
    @Test fun idleIsSharedAndRequiresNoGpsOrOrientation() {
        assertEquals(6_000L, DriveImmersionPolicy.TIMEOUT_MS)
        assertTrue(DriveImmersionPolicy.eligible(true, false, false, false))
    }

    @Test fun touchOverlaySplashAndOtherModulesCancelIdle() {
        assertFalse(DriveImmersionPolicy.eligible(true, false, true, false))
        assertFalse(DriveImmersionPolicy.eligible(true, false, false, true))
        assertFalse(DriveImmersionPolicy.eligible(true, true, false, false))
        assertFalse(DriveImmersionPolicy.eligible(false, false, false, false))
    }
}
