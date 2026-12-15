package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class LumaContinuityPolicyTest {
    @Test fun onlyActualOrientationSlotChangesAnimate() {
        assertTrue(LumaContinuityPolicy.shouldAnimate(false,true,true))
        assertTrue(LumaContinuityPolicy.shouldAnimate(true,false,true))
        assertFalse(LumaContinuityPolicy.shouldAnimate(true,true,true))
        assertFalse(LumaContinuityPolicy.shouldAnimate(true,false,false))
    }
}
