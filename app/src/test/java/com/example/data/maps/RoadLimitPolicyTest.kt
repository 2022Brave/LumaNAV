package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test
class RoadLimitPolicyTest {
    @Test fun highwayWindowsAreBoundedAndRetainOriginalIndices() {
        val points = (0..1000).map { 0.0 to it * 0.001 }
        val geometry = RouteMatcher.prepare(points)!!
        val window = RoadLimitPolicy.window(geometry, points.size, 500)!!
        assertTrue(window.contains(500))
        assertTrue(window.lastVertex - window.firstVertex <= 399)
        assertTrue(geometry.distanceAtVertex(window.lastVertex)!! -
            geometry.distanceAtVertex(window.firstVertex)!! <= 25_000.0)
        val coverage = RoadLimitPolicy.Coverage(window, List(window.lastVertex-window.firstVertex) { 80 })
        assertEquals(80, coverage.current(RouteMatch(2.0,1000.0,0.5,500),5f,false,100.0))
        assertNull(coverage.current(RouteMatch(2.0,1000.0,0.5,window.firstVertex),5f,false,100.0))
    }

    @Test fun explicitOnlyAndAmbiguousTransitionsHidden() {
        val values = RoadLimitPolicy.segmentLimits(5, listOf(RoadLimitPolicy.Span(0,3,80),RoadLimitPolicy.Span(3,4,0)))!!
        assertEquals(listOf(80,80,80,null), values)
        assertEquals(80,RoadLimitPolicy.current(values,RouteMatch(2.0,100.0,0.4,1),5f,false,100.0))
        assertNull(RoadLimitPolicy.current(values,RouteMatch(2.0,100.0,0.4,2),5f,false,100.0))
        assertNull(RoadLimitPolicy.current(values,RouteMatch(20.0,100.0,0.4,1),5f,false,100.0))
        assertNull(RoadLimitPolicy.segmentLimits(3,listOf(RoadLimitPolicy.Span(0,2,"unlimited"))))
        assertNull(RoadLimitPolicy.segmentLimits(3,listOf(RoadLimitPolicy.Span(0,2,80),RoadLimitPolicy.Span(1,2,60))))
    }
    @Test fun geometryMustAlign() {
        val a = listOf(30.0 to 78.0,30.01 to 78.0)
        assertTrue(RoadLimitPolicy.sameShape(a,a))
        assertFalse(RoadLimitPolicy.sameShape(a,a.reversed()))
    }
    @Test fun transientFailureGetsOneDelayedRetry() {
        assertFalse(RoadLimitPolicy.canRetryRegion(1,false,1000L,120999L))
        assertTrue(RoadLimitPolicy.canRetryRegion(1,false,1000L,121000L))
        assertFalse(RoadLimitPolicy.canRetryRegion(2,false,1000L,500000L))
        assertFalse(RoadLimitPolicy.canRetryRegion(1,true,1000L,500000L))
        assertFalse(RoadLimitPolicy.canRetryRegion(1,false,null,500000L))
    }
    @Test fun coverageCanReachTheDestinationWithoutUnnecessaryRefresh() {
        val tail = RoadLimitPolicy.Window(90, 100)
        assertTrue(tail.coversAhead(98, 100))
        assertTrue(tail.coversAhead(99, 100))
        assertFalse(tail.coversAhead(100, 100))
        assertFalse(tail.coversAhead(98, 120))
        assertTrue(RoadLimitPolicy.Window(40, 100).coversAhead(50, 120))
    }

    @Test fun invalidMatchOrTurnNeverDisplaysLimit() {
        val limits = listOf(80,80,80)
        assertNull(RoadLimitPolicy.current(limits,RouteMatch(2.0,100.0,0.4,1),5f,false,Double.NaN))
        assertNull(RoadLimitPolicy.current(limits,RouteMatch(2.0,100.0,Double.NaN,1),5f,false,100.0))
        assertNull(RoadLimitPolicy.current(limits,RouteMatch(2.0,-1.0,0.4,1),5f,false,100.0))
        assertFalse(RoadLimitPolicy.sameShape(listOf(91.0 to 0.0,91.0 to 1.0),listOf(91.0 to 0.0,91.0 to 1.0)))
    }

    @Test fun ambiguitySuppressesEvenExplicitlyAttributedSpeedLimit() {
        val match = RouteMatch(2.0, 100.0, .4, 1, ambiguousProgress = true)
        assertNull(RoadLimitPolicy.current(listOf(80, 80, 80), match, 5f, false, 100.0))
    }

}
