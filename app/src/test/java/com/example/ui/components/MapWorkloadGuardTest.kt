package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class MapWorkloadGuardTest {
    @Test fun sustainedPoorCadenceShedsWorkAndRecoveryIsDelayed() {
        val guard = MapWorkloadGuard()
        val slow = MapCadenceSummary(30,30.0,40.0)
        val fast = MapCadenceSummary(30,60.0,17.0)
        assertFalse(guard.observe(slow,120,1000))
        assertFalse(guard.observe(slow,120,2000))
        assertTrue(guard.observe(slow,120,3000))
        repeat(5) { assertTrue(guard.observe(fast,120,4000L+it*1000L)) }
        assertTrue(guard.observe(fast,120,34000))
        repeat(3) { assertTrue(guard.observe(fast,120,35000L+it*1000L)) }
        assertFalse(guard.observe(fast,120,38000))
    }
    @Test fun lowPowerProfileBreaksPoorCadenceSequence() {
        val guard = MapWorkloadGuard()
        val slow = MapCadenceSummary(30, 25.0, 40.0)
        assertFalse(guard.observe(slow, 120, 1000L))
        assertFalse(guard.observe(slow, 120, 2000L))
        assertFalse(guard.observe(slow, 30, 3000L))
        assertFalse(guard.observe(slow, 120, 4000L))
        assertFalse(guard.observe(slow, 120, 5000L))
        assertTrue(guard.observe(slow, 120, 6000L))
    }

    @Test fun limitedBudgetMatchesDeviceCapacity() {
        assertEquals(60, MapWorkloadGuard.limitedFps(120))
        assertEquals(45, MapWorkloadGuard.limitedFps(60))
        assertEquals(30, MapWorkloadGuard.limitedFps(30))
    }
    @Test fun regularButVerySlowFramesReduceWorkload() {
        val guard = MapWorkloadGuard()
        val lowThroughput = MapCadenceSummary(30, 25.0, 40.0)
        assertFalse(guard.observe(lowThroughput, 60, 1_000L))
        assertFalse(guard.observe(lowThroughput, 60, 2_000L))
        assertTrue(guard.observe(lowThroughput, 60, 3_000L))
    }

    @Test fun marginalCadenceDoesNotTriggerPrematureRecovery() {
        val guard = MapWorkloadGuard()
        val slow = MapCadenceSummary(30, 25.0, 40.0)
        repeat(3) { guard.observe(slow, 120, 1_000L + it * 1_000L) }
        val marginal = MapCadenceSummary(30, 45.0, 24.0)
        repeat(40) { assertTrue(guard.observe(marginal, 120, 4_000L + it * 1_000L)) }
    }
}
