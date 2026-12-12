package com.example.core.cockpit
import org.junit.Assert.*
import org.junit.Test

class CockpitAdaptationPolicyTest {
    @Test fun ambientDwellAndHysteresis() {
        val p = AmbientLightPolicy()
        assertEquals(CockpitLightMode.DAY, p.update(null, 12, 0))
        assertEquals(CockpitLightMode.DAY, p.update(10f, 12, 1000))
        assertEquals(CockpitLightMode.DAY, p.update(10f, 12, 8999))
        assertEquals(CockpitLightMode.NIGHT, p.update(10f, 12, 9000))
        assertEquals(CockpitLightMode.NIGHT, p.update(500f, 12, 10000))
        assertEquals(CockpitLightMode.NIGHT, p.update(2000f, 12, 11000))
        assertEquals(CockpitLightMode.DAY, p.update(2000f, 12, 16000))
        assertEquals(CockpitLightMode.NIGHT, p.update(Float.NaN, 23, 17000))
    }
    @Test fun movingLockSurvivesUnknownFixAndNeedsConfirmedStop() {
        val p = DrivingFocusPolicy()
        assertFalse(p.update(true,false,0,0))
        assertTrue(p.update(true,true,20,1000))
        assertTrue(p.update(true,true,0,2000))
        assertTrue(p.update(true,false,0,18000))
        assertTrue(p.update(true,true,0,19000))
        assertTrue(p.update(true,true,0,23000))
        assertTrue(p.update(true,true,0,27000))
        assertTrue(p.update(true,true,0,30999))
        assertFalse(p.update(true,true,0,31000))
        assertTrue(p.update(true,true,8,32000))
        assertFalse(p.update(false,false,0,33000))
    }
    @Test fun repeatedOrOldFixCannotUnlockDrivingFocus() {
        val p = DrivingFocusPolicy()
        assertTrue(p.update(true,true,40,1000,1000))
        assertTrue(p.update(true,true,0,2000,2000))
        assertTrue(p.update(true,true,0,6000,2000))
        assertTrue(p.update(true,true,0,14000,2000))
        assertTrue(p.update(true,true,0,15000,15000))
        assertTrue(p.update(true,true,0,19000,19000))
        assertTrue(p.update(true,true,0,23000,23000))
        assertFalse(p.update(true,true,0,27000,27000))
    }
    @Test fun brightnessNeverOverridesAutomaticOrExistingWindowPreference() {
        assertEquals(.35f, nightBrightnessCap(255,false,-1f)!!,.001f)
        assertNull(nightBrightnessCap(255,true,-1f))
        assertNull(nightBrightnessCap(255,false,.8f))
        assertNull(nightBrightnessCap(30,false,-1f))
        assertNull(nightBrightnessCap(null,false,-1f))
    }
}
