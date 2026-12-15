package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test
class RoadLimitPolicyTest {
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
}
