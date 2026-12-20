package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test

/** Compare the indexed fallback to the original exhaustive scan, including
 * every evidence field, rather than just checking that a road was selected. */
class RouteGlobalSearchParityTest {
    private fun assertParity(points: List<Pair<Double, Double>>, observations: List<Pair<Double, Double>>,
        allowed: ClosedFloatingPointRange<Double>? = null, preferred: Double? = null,
        bearings: List<Int?> = listOf(null, 0, 90, 180, 270)) {
        val pruned = RouteMatcher.prepare(points)!!
        val exhaustive = PreparedRoute(points, pruneGlobalSearch = false)
        for ((lat, lon) in observations) for (bearing in bearings) {
            val expected = exhaustive.match(lat, lon, preferred, allowed, bearing, 25f)
            val actual = pruned.match(lat, lon, preferred, allowed, bearing, 25f)
            assertEquals("fix $lat,$lon bearing $bearing", expected, actual)
        }
    }

    @Test fun longRouteRetainsGlobalFallbackAndLocalWindowWinners() {
        val points = (0..2048).map { i -> (27.0 + i * .0007) to (77.0 + (i % 80) * .00003) }
        val fixes = listOf(26.99 to 77.0, 27.35 to 77.001, 27.9 to 77.002,
            28.1 to 77.01, 28.44 to 77.001, 29.0 to 76.9)
        assertParity(points, fixes)
        assertParity(points, fixes, 0.2..0.35, .3)
        assertParity(points, fixes, 0.75..0.9, .8)
    }

    @Test fun distantFoldedLegsAndPreferredTiesAreNotPruned() {
        val first = (0..250).map { i -> 28.0 to 77.0 + i * .00003 }
        val next = (1..250).map { i -> 28.00007 to 77.0075 - i * .00003 }
        val points = first + next + first
        val fixes = listOf(28.00012 to 77.004, 27.99988 to 77.004, 28.00004 to 77.0074)
        assertParity(points, fixes, 0.0..1.0, .2)
        assertParity(points, fixes, 0.5..1.0, .8)
        assertParity(points, fixes)
    }

    @Test fun dateLineCrossingsAndPolarLongitudesRetainExactMatches() {
        val points = (0..160).map { i ->
            val lon = 179.7 + i * .006
            (65.0 + i * .0001) to (if (lon > 180.0) lon - 360.0 else lon)
        }
        val fixes = listOf(65.01 to 179.75, 65.01 to -179.99, 65.008 to 180.0,
            65.011 to -179.5, 65.02 to 0.0)
        assertParity(points, fixes, 0.1..0.9, .6)
        assertParity(points, fixes)
        val polar = (0..160).map { i -> 89.98 to (-160.0 + i * 2.0) }
        assertParity(polar, listOf(89.99 to 180.0, 89.99 to -51.0, 89.97 to 43.0, 89.9 to 0.0))
    }

    @Test fun duplicateVerticesAndExactWindowBoundariesDoNotChangeEvidence() {
        val points = (0..96).flatMap { i -> List(3) { 28.0 to 77.0 + i * .0001 } }
        assertParity(points, listOf(28.0002 to 77.0032, 28.0002 to 77.0064),
            (1.0 / 3.0)..(2.0 / 3.0), .5)
    }
}
