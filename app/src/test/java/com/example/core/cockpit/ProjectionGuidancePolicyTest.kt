package com.example.core.cockpit

import org.junit.Assert.*
import org.junit.Test

class ProjectionGuidancePolicyTest {
    @Test fun externalDirectionDoesNotInventDistance() {
        val state = ProjectionGuidancePolicy.resolve(true, true, "Google Maps Sync", "Head west", "--")
        assertTrue(state.showManeuver)
        assertNull(state.distance)
        assertEquals("Google Maps Sync", state.status)
    }
    @Test fun interruptedExternalSourceNeverDisplaysOldTurn() {
        val state = ProjectionGuidancePolicy.resolve(true, true, "External sync interrupted", "Turn left", "25 m")
        assertFalse(state.showManeuver)
        assertNull(state.distance)
    }
    @Test fun nativeDistanceAndIdleArePreserved() {
        assertEquals("25 m", ProjectionGuidancePolicy.resolve(true, false, null, "Turn left", "25 m").distance)
        assertFalse(ProjectionGuidancePolicy.resolve(false, false, null, "Turn left", "25 m").showManeuver)
    }
    @Test fun orientationLabelsDoNotInventNorth() {
        assertEquals("UNAVAILABLE", MapFacingPolicy.display(MapFacingPolicy.choose(null,null,null)))
        assertEquals("W · 270°", MapFacingPolicy.display(MapFacingPolicy.choose(null,270,null)))
        assertEquals("N · 000°", MapFacingPolicy.display(MapFacingPolicy.choose(0,270,null)))
    }

    @Test fun waitingForAcceptedNativePositionIsStatusNotAManeuver() {
        val state = ProjectionGuidancePolicy.resolve(true, false, "Valhalla",
            "Matching current route position", "120 m")
        assertFalse(state.showManeuver)
        assertNull(state.distance)
        assertEquals("MATCHING ROUTE POSITION", state.status)
    }

    @Test fun ambiguousRoadPositionIsStatusNotTurnOrDistance() {
        val state = ProjectionGuidancePolicy.resolve(true, false, "Valhalla",
            com.example.data.maps.RoutePositionStatus.UNCERTAIN, "80 m")
        assertFalse(state.showManeuver)
        assertNull(state.distance)
        assertEquals("ROUTE POSITION UNCERTAIN", state.status)
    }

}
