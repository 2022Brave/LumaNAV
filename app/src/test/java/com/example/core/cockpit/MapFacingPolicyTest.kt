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
    @Test fun snapOnlyToNearbyAcceptedProgress() {
        assertTrue(MapFacingPolicy.canSnap(.3, 8.0))
        assertFalse(MapFacingPolicy.canSnap(.3, 8.1))
        assertFalse(MapFacingPolicy.canSnap(.3, Double.NaN))
        assertFalse(MapFacingPolicy.canSnap(0.0, 1.0))
        assertFalse(MapFacingPolicy.canSnap(1.0, 1.0))
    }
    @Test fun markerSurvivesStopsButClearsOnFixLoss() {
        assertEquals(90, MapFacingPolicy.marker(true, 90, 45, 10))
        assertEquals(45, MapFacingPolicy.marker(true, null, 45, 10))
        assertEquals(350, MapFacingPolicy.marker(true, null, null, -10))
        assertEquals(null, MapFacingPolicy.marker(false, 90, 45, 10))
    }

    @Test fun activeJourneyRetainsKnownTravelCourseInsteadOfPhoneRotation() {
        assertEquals(MapFacingPolicy.Facing(90, "LAST TRAVEL HEADING"),
            MapFacingPolicy.choose(null, 270, 180, retainedCourse = 90))
        assertEquals(MapFacingPolicy.Facing(120, "TRAVEL UP"),
            MapFacingPolicy.choose(120, 270, 180, retainedCourse = 90))
    }

    @Test fun unconfirmedProgressMustNotSnapLiveArrowToOldRoutePosition() {
        val policy = com.example.data.maps.RoutePositionStatus
        assertFalse(policy.allowsMarkerSnap(policy.UNCERTAIN))
        assertFalse(policy.allowsMarkerSnap("Rechecking route position"))
        assertFalse(policy.allowsMarkerSnap("Matching current route position"))
        assertFalse(policy.allowsMarkerSnap("Waiting for GPS fix"))
        assertTrue(policy.allowsMarkerSnap("Turn right onto NH 19"))
    }

}
