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
}
