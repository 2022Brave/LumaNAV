package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test

class NavigationIntelligenceV2Test {
    @Test fun closeTurnsExposeFollowingStepWithoutReplacingPrimary() {
        val tracker = NavigationProgressTracker(1000.0, 10, listOf(
            RouteManeuver(100.0, "A", "Turn left"),
            RouteManeuver(112.0, "B", "Turn right")
        ))
        val before = tracker.update(RouteMatch(1.0, 950.0, .05, 0), 5f, 950.0, 1000L)!!
        assertEquals("Turn left", before.maneuver?.instruction)
        assertEquals("Turn right", before.followingManeuver?.instruction)
        assertEquals(12.0, before.gapToFollowingMeters!!, .001)
        val after = tracker.update(RouteMatch(1.0, 894.0, .106, 1), 5f, 894.0, 2000L)!!
        assertEquals("Turn right", after.maneuver?.instruction)
        assertNull(after.followingManeuver)
    }

    @Test fun directionBreaksTieBetweenOpposingOverlappingSegments() {
        val route = RouteMatcher.prepare(listOf(29.0 to 78.0, 29.001 to 78.0, 29.0 to 78.0))!!
        assertEquals(0, route.match(29.0005, 78.0, travelBearing = 0)?.segmentIndex)
        assertEquals(1, route.match(29.0005, 78.0, travelBearing = 180)?.segmentIndex)
    }

    @Test fun unknownRoadUseIsNotEvidenceOfSurfaceRoad() {
        val values = RoadStructurePolicy.segments(3, listOf(
            RoadStructurePolicy.Edge(0, 1, null, "unknown"),
            RoadStructurePolicy.Edge(1, 2, false, "road")
        ))!!
        assertNull(values[0])
        assertEquals(false, values[1]?.ramp)
    }

    @Test fun tunnelCannotBeClassifiedAsBridgeRamp() {
        val route = RouteMatcher.prepare((0..5).map { (29.0 + it * .0003) to 78.0 })!!
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 1, false, "road", false),
            RoadStructurePolicy.Edge(1, 2, false, "ramp", false),
            RoadStructurePolicy.Edge(2, 5, true, "road", true)
        ))!!
        assertNull(RoadStructurePolicy.hint(RoadLimitPolicy.Window(0, 5), values, route,
            RouteMatch(2.0, route.lengthMeters, 0.0, 0), 8f, 35.0))
    }
}
