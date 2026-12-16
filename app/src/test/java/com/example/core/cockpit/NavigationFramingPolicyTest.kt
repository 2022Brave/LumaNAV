package com.example.core.cockpit

import org.junit.Assert.*
import org.junit.Test

class NavigationFramingPolicyTest {
    @Test fun highwayAndJunctionHysteresis() {
        val p = NavigationFramingPolicy()
        fun frame(speed: Int, distance: Double) = p.profile(true,speed,distance,true,false,false,false,true)
        assertEquals(14.1,frame(70,1000.0).zoom,0.001)
        assertEquals(14.1,frame(56,1000.0).zoom,0.001)
        assertEquals(15.8,frame(70,170.0).zoom,0.001)
        assertEquals(15.8,frame(70,240.0).zoom,0.001)
        assertEquals(14.1,frame(70,270.0).zoom,0.001)
        assertEquals(16.0,frame(50,1000.0).zoom,0.001)
    }
    @Test fun noSpeculativeLookAheadAndAmbientStaysFlat() {
        val p = NavigationFramingPolicy()
        assertEquals(0.0,p.profile(true,70,1000.0,false,false,false,false,true).lookAheadMeters,0.001)
        assertEquals(14.1,p.profile(true,70,1000.0,false,false,false,false,true).zoom,0.001)
        val aod = p.profile(true,70,1000.0,true,true,true,false,true)
        assertEquals(0.0,aod.tilt,0.001)
        assertEquals(0.0,aod.lookAheadMeters,0.001)
        assertEquals(30.0 to 78.0,NavigationFramingPolicy.ahead(30.0,78.0,null,85.0))
        assertTrue(NavigationFramingPolicy.ahead(30.0,78.0,0,85.0).first > 30.0)
    }
    @Test fun idleProjectionMapsShowWiderContext() {
        val p = NavigationFramingPolicy()
        val normal = p.profile(false, null, null, false, false, false, false, false)
        val ambient = p.profile(false, null, null, false, true, false, true, false)
        val hud = p.profile(false, null, null, false, false, false, true, true)
        assertTrue(ambient.zoom < normal.zoom)
        assertTrue(hud.zoom < normal.zoom)
        assertEquals(0.0, ambient.lookAheadMeters, .001)
    }
    @Test fun distancesAndHorizonAreBounded() {
        assertEquals(1500.0,NavigationFramingPolicy.distanceMeters("1.5 km")!!,0.01)
        assertEquals(304.8,NavigationFramingPolicy.distanceMeters("1000 ft")!!,0.01)
        assertNull(NavigationFramingPolicy.distanceMeters("12 km left"))
        assertNull(NavigationFramingPolicy.distanceMeters("--"))
        assertEquals(2200.0,NavigationFramingPolicy.ribbonHorizon(80,1000.0),0.01)
        assertEquals(200.0,NavigationFramingPolicy.ribbonHorizon(80,25.0),0.01)
    }
}
