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

    @Test fun lateRouteCanBeRetainedWithoutPublishingStaleStartGuidance() {
        assertTrue(RouteResponseFreshness.canUseStartGuidance(true, 8.0, 5.0, 9f))
        assertFalse(RouteResponseFreshness.canUseStartGuidance(false, 8.0, 5.0, 9f))
        assertFalse(RouteResponseFreshness.canUseStartGuidance(true, 80.0, 5.0, 9f))
        assertFalse(RouteResponseFreshness.canUseStartGuidance(true, 8.0, 25.0, 9f))
        assertFalse(RouteResponseFreshness.canUseStartGuidance(true, 8.0, 5.0, 30f))
        assertFalse(RouteResponseFreshness.canUseStartGuidance(true, null, null, 9f))
    }
}
