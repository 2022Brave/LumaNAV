package com.example.core.performance

import org.junit.Assert.assertEquals
import org.junit.Test

class ThermalRecoveryGuardTest {
    @Test fun heatImmediateAndCoolingDelayed() {
        val guard = ThermalRecoveryGuard()
        assertEquals(0, guard.update(0, 0))
        assertEquals(3, guard.update(3, 1000))
        assertEquals(3, guard.update(0, 2000))
        assertEquals(3, guard.update(0, 31_999))
        assertEquals(0, guard.update(0, 32_000))
    }
    @Test fun unknownSampleInterruptsCoolingWindow() {
        val guard = ThermalRecoveryGuard()
        assertEquals(3, guard.update(3, 0))
        assertEquals(3, guard.update(0, 1000))
        assertEquals(3, guard.update(-1, 20_000))
        assertEquals(3, guard.update(0, 32_000))
        assertEquals(3, guard.update(0, 61_999))
        assertEquals(0, guard.update(0, 62_000))
    }

    @Test fun fluctuationAndUnknownDoNotReleaseProtection() {
        val guard = ThermalRecoveryGuard()
        assertEquals(3, guard.update(3, 0))
        assertEquals(3, guard.update(1, 1000))
        assertEquals(3, guard.update(-1, 2000))
        assertEquals(3, guard.update(2, 31_000))
        assertEquals(3, guard.update(2, 60_999))
        assertEquals(2, guard.update(2, 61_000))
    }
}
