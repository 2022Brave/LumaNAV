package com.example.car

import org.junit.Assert.*
import org.junit.Test

class HostViewportPolicyTest {
    @Test fun emptyOrOutOfRangeVisibleAreaFallsBackToStableHostArea() {
        val policy = HostViewportPolicy()
        policy.stable(HostViewportPolicy.Bounds(80, 50, 1200, 740))
        policy.visible(HostViewportPolicy.Bounds(0, 0, 0, 0))
        assertEquals(HostViewportPolicy.Padding(80, 50, 80, 60), policy.padding(1280, 800))
        policy.visible(HostViewportPolicy.Bounds(2000, 2000, 3000, 3000))
        assertEquals(HostViewportPolicy.Padding(80, 50, 80, 60), policy.padding(1280, 800))
    }

    @Test fun visibleAreaWinsAndIsClippedToActualSurface() {
        val policy = HostViewportPolicy()
        policy.stable(HostViewportPolicy.Bounds(80, 50, 1200, 740))
        policy.visible(HostViewportPolicy.Bounds(-20, 25, 1300, 800))
        assertEquals(HostViewportPolicy.Padding(0, 25, 0, 0), policy.padding(1280, 800))
        assertNull(policy.padding(0, 800))
        policy.clear()
        assertNull(policy.padding(1280, 800))
    }
}
