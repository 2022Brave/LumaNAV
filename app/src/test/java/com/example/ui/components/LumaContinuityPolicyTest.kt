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
    @Test fun layoutChangesUseTheSameContinuityDecisionAsRotation() {
        val arc = com.example.data.model.DriveLayoutStyle.ARC
        val sport = com.example.data.model.DriveLayoutStyle.SPORT
        assertTrue(LumaContinuityPolicy.shouldAnimate(arc to true, sport to true, true))
        assertTrue(LumaContinuityPolicy.shouldAnimate(arc to true, arc to false, true))
        assertFalse(LumaContinuityPolicy.shouldAnimate(arc to true, sport to true, false))
        assertFalse(LumaContinuityPolicy.shouldAnimate(arc to true, arc to true, true))
    }
}
