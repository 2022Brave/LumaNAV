package com.example.data.maps

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NavigationIntelligenceTest {
    @Test fun preferencesOnlySendRequestedCostingKeys() {
        assertTrue(RoutingPreferences().costingOptions().isEmpty())
        assertEquals(mapOf("use_tolls" to 0.0, "use_ferry" to 0.0),
            RoutingPreferences(avoidTolls = true, avoidFerries = true).costingOptions())
        assertEquals(mapOf("use_highways" to 0.0), RoutingPreferences(avoidHighways = true).costingOptions())
    }

    @Test fun preservesProviderLaneOrderAndDistinguishesActiveAndValid() {
        val lanes = parseValhallaLanes(JSONArray("""[{"directions":8,"active":8},{"directions":10,"valid":8},{"directions":2}]"""))
        assertEquals(listOf(NavigationLane("←",true,true), NavigationLane("←",true,false), NavigationLane("↑",false,false)), lanes)
    }

    @Test fun hidesUnknownOrInconsistentLaneData() {
        assertTrue(parseValhallaLanes(null).isEmpty())
        assertTrue(parseValhallaLanes(JSONArray("""[{"directions":8,"active":64}]""")).isEmpty())
        assertTrue(parseValhallaLanes(JSONArray("""[{"directions":2}]""")).isEmpty())
        assertTrue(parseValhallaLanes(JSONArray("""[{"directions":2048,"valid":2048}]""")).isEmpty())
    }

    @Test fun laneDataFollowsManeuverProgress() {
        val lanes = listOf(NavigationLane("←", true, true))
        val tracker = NavigationProgressTracker(1000.0, 10,
            listOf(RouteManeuver(100.0,"A","Turn left",lanes),RouteManeuver(400.0,"B","Turn right")))
        assertEquals(lanes, tracker.update(RouteMatch(0.0,950.0,.05,0),8f,950.0,1000L)?.maneuver?.lanes)
        assertEquals(emptyList<NavigationLane>(), tracker.update(RouteMatch(0.0,870.0,.13,0),8f,870.0,3000L)?.maneuver?.lanes)
    }
}
