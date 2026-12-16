package com.example.ui.components
import org.junit.Assert.assertEquals
import org.junit.Test

class LumaMotionTimingTest {
    @Test fun reducedMotionIsInstant() {
        assertEquals(0, LumaMotionTiming.duration(LumaMotionTiming.REVEAL, true))
        assertEquals(0, LumaMotionTiming.duration(LumaMotionTiming.STANDARD, true, true))
    }
    @Test fun constrainedMotionIsBounded() {
        assertEquals(120, LumaMotionTiming.duration(LumaMotionTiming.REVEAL, false, true))
        assertEquals(160, LumaMotionTiming.duration(LumaMotionTiming.EXIT, false))
        assertEquals(80, LumaMotionTiming.duration(80, false, true))
    }
}
