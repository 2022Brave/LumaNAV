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
}
