package com.example.core.performance

import org.junit.Assert.*
import org.junit.Test

class FrameTimingSummaryTest {
    @Test fun boundedTimingAndDroppedReports() {
        val a = FrameTimingAccumulator(3)
        a.record(10_000_000, 16_000_000, 0)
        a.record(20_000_000, 16_000_000, 2)
        a.record(30_000_000, -1, 0)
        a.record(99_000_000, 1, 1)
        val s = a.summary()
        assertEquals(3, s.samples)
        assertEquals(20.0, s.meanMs, .001)
        assertEquals(30.0, s.p95Ms, .001)
        assertEquals(3L, s.droppedReports)
        assertEquals(1, s.overBudget)
    }
    @Test fun unknownAndUnsafeDevicesCannotRunLens() {
        assertTrue(canRunRefractionLab(33,true,true,false,0,false))
        assertFalse(canRunRefractionLab(32,true,true,false,0,false))
        assertFalse(canRunRefractionLab(36,false,true,false,0,false))
        assertFalse(canRunRefractionLab(36,true,false,false,0,false))
        assertFalse(canRunRefractionLab(36,true,true,true,0,false))
        assertFalse(canRunRefractionLab(36,true,true,false,-1,false))
        assertFalse(canRunRefractionLab(36,true,true,false,2,false))
        assertFalse(canRunRefractionLab(36,true,true,false,0,true))
    }
}
