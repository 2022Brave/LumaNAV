package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test
class RouteResponseFreshnessTest {
    @Test fun rejectsLateRouteOnlyWithStrongEvidence() {
        assertTrue(RouteResponseFreshness.reject(180.0,120.0,8f))
        assertFalse(RouteResponseFreshness.reject(180.0,20.0,8f))
        assertFalse(RouteResponseFreshness.reject(40.0,120.0,8f))
        assertFalse(RouteResponseFreshness.reject(180.0,120.0,70f))
        assertFalse(RouteResponseFreshness.reject(180.0,null,8f))
    }
}
