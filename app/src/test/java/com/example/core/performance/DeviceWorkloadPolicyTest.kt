package com.example.core.performance

import org.junit.Assert.*
import org.junit.Test

class DeviceWorkloadPolicyTest {
    @Test fun reportedPalmBayApi28And3814MiBUsesConstrainedBudget() {
        assertTrue(DeviceWorkloadSample(28, 3814, false, false).constrained)
        assertTrue(DeviceWorkloadSample(30, 4096, false, false).constrained)
        assertFalse(DeviceWorkloadSample(28, 8192, false, false).constrained)
        assertFalse(DeviceWorkloadSample(28, null, false, false).constrained)
        assertFalse(DeviceWorkloadSample(36, 3814, false, false).constrained)
        assertTrue(DeviceWorkloadSample(36, null, true, null).constrained)
    }
    @Test fun constrainedMapCapDoesNotRequestUnsupportedRefreshOrResolution() {
        val panel = DisplayModeSpec(1,1280,800,60.000004f)
        val result = DisplayPerformancePolicy.decide(PerformanceProfile.MAXIMUM, panel, listOf(panel),
            false, false, -1, false, deviceConstrained = true)
        assertEquals(60f, result.requestedHz, .01f)
        assertEquals(0, result.requestedModeId)
        assertEquals(30, result.mapFps)
        assertTrue(result.reduceMotion)
        assertEquals("Constrained hardware", result.reason)
        assertEquals(30, DisplayPerformancePolicy.hostMapFps(panel.hz, false, true, -1))
    }
    @Test fun memoryPressureLimitsOnlyWorkloadAndRecoversAfterStableInterval() {
        val guard = MemoryPressureGuard()
        assertFalse(guard.update(null, 0))
        assertTrue(guard.update(true, 1000))
        assertTrue(guard.update(false, 2000))
        assertTrue(guard.update(null, 32000))
        assertTrue(guard.update(false, 33000))
        assertTrue(guard.update(false, 62999))
        assertFalse(guard.update(false, 63000))
        val panel = DisplayModeSpec(9,1440,3120,120f)
        val limited = DisplayPerformancePolicy.decide(PerformanceProfile.MAXIMUM, panel, listOf(panel),
            false, false, 0, false, memoryPressure = true)
        assertEquals(30, limited.mapFps)
        assertEquals(0, limited.requestedModeId)
        val healthy = DisplayPerformancePolicy.decide(PerformanceProfile.MAXIMUM, panel, listOf(panel),
            false, false, 0, false)
        assertEquals(120, healthy.mapFps)
        assertEquals(9, healthy.requestedModeId)
    }
}
