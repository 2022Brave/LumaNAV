package com.example.core.cockpit
import org.junit.Assert.*
import org.junit.Test

class MapFacingPolicyTest {
    @Test fun liveCourseWinsAndCompassDoesNotRequireMovement() {
        assertEquals(MapFacingPolicy.Facing(270,"TRAVEL UP"), MapFacingPolicy.choose(270,90,180))
        assertEquals(MapFacingPolicy.Facing(90,"COMPASS UP"), MapFacingPolicy.choose(null,90,180))
    }
    @Test fun lossRetainsKnownOrientationWithoutInventingNorth() {
        assertEquals(MapFacingPolicy.Facing(180,"LAST HEADING"), MapFacingPolicy.choose(null,null,180))
        assertNull(MapFacingPolicy.choose(null,null,null).degrees)
    }
    @Test fun smoothingUsesShortestArcAndIgnoresTinyNoise() {
        assertEquals(359, MapFacingPolicy.smooth(359,0))
        assertEquals(0, MapFacingPolicy.smooth(355,8))
        assertEquals(270, MapFacingPolicy.smooth(null,-90))
    }
}
