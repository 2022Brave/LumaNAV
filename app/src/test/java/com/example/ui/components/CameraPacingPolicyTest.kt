package com.example.ui.components
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraPacingPolicyTest {
    @Test fun followsTypicalFixCadenceWithBoundedDuration() {
        val policy = CameraPacingPolicy()
        assertEquals(600, policy.duration(1000L, true))
        assertEquals(920, policy.duration(2000L, true))
        assertEquals(460, policy.duration(2500L, true))
        assertEquals(1100, policy.duration(4000L, true))
    }
    @Test fun stationaryAndIrregularUpdatesAreBounded() {
        val policy = CameraPacingPolicy()
        assertEquals(320, policy.duration(1000L, false))
        assertEquals(600, policy.duration(1001L, true))
        assertEquals(320, policy.duration(7000L, true))
        policy.reset()
        assertEquals(600, policy.duration(8000L, true))
    }
}
