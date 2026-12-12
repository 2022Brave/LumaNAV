package com.example.core.cockpit
import com.example.data.model.DashboardSplitRatio
import org.junit.Assert.*
import org.junit.Test
class CockpitStudioTest {
    @Test fun scaleAndProportionsAreBounded() {
        assertEquals(1f, CockpitSizing.hudScale(Float.NaN),0f)
        assertEquals(1.2f,CockpitSizing.hudScale(9f),0f)
        assertEquals(.3f,CockpitSizing.instrumentWeight(DashboardSplitRatio.RATIO_70_30,800f),.001f)
        assertEquals(.5f,CockpitSizing.instrumentWeight(DashboardSplitRatio.RATIO_50_50,800f),.001f)
        assertEquals(.34f,CockpitSizing.instrumentWeight(DashboardSplitRatio.FULL_MAPS,400f),.001f)
    }
    @Test fun flatGestureRequiresUprightAndContinuousStoppedEvidence() {
        val g = FlatHudGesture()
        for (t in 0L..2000L step 100) assertFalse(g.update(0f,0f,9.8f,t,true))
        for (t in 2100L..3100L step 100) assertFalse(g.update(0f,9.8f,0f,t,true))
        for (t in 3200L..4600L step 100) assertFalse(g.update(0f,0f,9.8f,t,true))
        assertTrue(g.update(0f,0f,9.8f,4700L,true))
        assertFalse(g.update(0f,0f,9.8f,4800L,true))
    }
    @Test fun movementAndSampleGapDisarm() {
        val g = FlatHudGesture()
        for (t in 0L..1000L step 100) g.update(0f,9.8f,0f,t,true)
        assertFalse(g.update(0f,0f,9.8f,1100L,false))
        for (t in 1200L..3000L step 100) assertFalse(g.update(0f,0f,9.8f,t,true))
        for (t in 3100L..4100L step 100) g.update(0f,9.8f,0f,t,true)
        for (t in 5000L..7000L step 100) assertFalse(g.update(0f,0f,9.8f,t,true))
    }
}
