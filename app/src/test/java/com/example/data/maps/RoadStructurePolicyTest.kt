package com.example.data.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoadStructurePolicyTest {
    private val route = RouteMatcher.prepare((0..5).map { (29.0 + it * 0.0003) to 78.0 })!!
    private val window = RoadLimitPolicy.Window(0, 5)
    private val match = RouteMatch(2.0, route.lengthMeters, 0.0, 0)

    @Test fun matchedRampAndBridgeProduceConservativeHint() {
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 1, false, "road"),
            RoadStructurePolicy.Edge(1, 2, false, "ramp"),
            RoadStructurePolicy.Edge(2, 5, true, "road")
        ))!!
        assertEquals("Ramp leads onto mapped bridge",
            RoadStructurePolicy.hint(window, values, route, match, 8f, 35.0))
        assertNull(RoadStructurePolicy.hint(window, values, route, match, 25f, 35.0))
        assertNull(RoadStructurePolicy.hint(window, values, route, match, 8f, 300.0))
    }

    @Test fun ordinaryBridgeOrMissingRampEvidenceDoesNotProduceHint() {
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 2, false, "road"),
            RoadStructurePolicy.Edge(2, 5, true, "road")
        ))!!
        assertNull(RoadStructurePolicy.hint(window, values, route, match, 8f, 35.0))
        val missing = values.toMutableList().apply { this[0] = null }
        assertNull(RoadStructurePolicy.hint(window, missing, route, match, 8f, 35.0))
    }

    @Test fun explicitBridgeToRampTransitionCanDescribeExit() {
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 1, true, "road"),
            RoadStructurePolicy.Edge(1, 2, false, "ramp"),
            RoadStructurePolicy.Edge(2, 5, false, "road")
        ))!!
        assertEquals("Exit mapped bridge via ramp",
            RoadStructurePolicy.hint(window, values, route, match, 8f, 35.0))
        val unknown = values.toMutableList().apply { this[1] = RoadStructurePolicy.Segment(null, true) }
        assertNull(RoadStructurePolicy.hint(window, unknown, route, match, 8f, 35.0))
    }

    @Test fun separatedRampAndBridgeCannotProduceHint() {
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 1, false, "road"),
            RoadStructurePolicy.Edge(1, 2, false, "ramp"),
            RoadStructurePolicy.Edge(2, 3, false, "road"),
            RoadStructurePolicy.Edge(3, 5, true, "road")
        ))!!
        assertNull(RoadStructurePolicy.hint(window, values, route, match, 8f, 35.0))
    }

    @Test fun overlappingOrInvalidSpansRejected() {
        assertNull(RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 3, true, "ramp"),
            RoadStructurePolicy.Edge(2, 5, false, "road")
        )))
    }

    @Test fun laterRampDoesNotDescribeTheCurrentJunction() {
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 3, false, "road"),
            RoadStructurePolicy.Edge(3, 4, false, "ramp"),
            RoadStructurePolicy.Edge(4, 5, true, "road")
        ))!!
        assertNull(RoadStructurePolicy.hint(window, values, route, match, 8f, 30.0))
        assertEquals("Ramp leads onto mapped bridge",
            RoadStructurePolicy.hint(window, values, route, match, 8f, 100.0))
    }

    @Test fun ambiguitySuppressesEvenMappedBridgeTransition() {
        val values = RoadStructurePolicy.segments(6, listOf(
            RoadStructurePolicy.Edge(0, 1, false, "road"),
            RoadStructurePolicy.Edge(1, 2, false, "ramp"),
            RoadStructurePolicy.Edge(2, 5, true, "road")
        ))!!
        assertNull(RoadStructurePolicy.hint(window, values, route,
            match.copy(ambiguousProgress = true), 8f, 35.0))
    }

}
