package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test

class RemainingRouteGeometryTest {
    @Test fun trimsByDistanceNotVertexIndex() {
        val points = listOf(0.0 to 0.0, 0.0 to .001, 0.0 to .009, 0.0 to .01)
        val route = RouteMatcher.prepare(points)!!
        val tail = route.remainingPoints(.5)
        assertEquals(3, tail.size)
        assertEquals(.005, tail.first().second, 1e-8)
        assertEquals(points.last(), tail.last())
        assertFalse(tail.contains(points[0]))
        assertFalse(tail.contains(points[1]))
    }
    @Test fun exactlyAtVertexAndDuplicateVertices() {
        val points = listOf(0.0 to 0.0, 0.0 to .01, 0.0 to .01, 0.0 to .02)
        val route = RouteMatcher.prepare(points)!!
        val tail = route.remainingPoints(.5)
        assertEquals(2, tail.size)
        assertEquals(.01, tail.first().second, 1e-8)
        assertEquals(points.last(), tail.last())
    }
    @Test fun loopPreservesFutureRevisitButDropsEarlierLeg() {
        val points = listOf(0.0 to 0.0, 0.0 to .01, 0.0 to 0.0, .01 to 0.0)
        val route = RouteMatcher.prepare(points)!!
        val tail = route.remainingPoints(.5)
        assertEquals(3, tail.size)
        assertEquals(.005, tail.first().second, 1e-8)
        assertEquals(points[2], tail[1])
        assertEquals(points.last(), tail.last())
        assertEquals(points, route.remainingPoints(0.0))
    }
    @Test fun arrivalAndInvalidProgressNeverResurrectFullRoute() {
        val route = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to .01))!!
        for (fraction in listOf(1.0,1.1,-.1,Double.NaN,Double.POSITIVE_INFINITY))
            assertTrue(route.remainingPoints(fraction).isEmpty())
    }
    @Test fun antimeridianInterpolation() {
        val route = RouteMatcher.prepare(listOf(10.0 to 179.99,10.0 to -179.99))!!
        val tail = route.remainingPoints(.5)
        assertEquals(180.0,kotlin.math.abs(tail.first().second),1e-6)
        assertEquals(10.0 to -179.99,tail.last())
    }
}
