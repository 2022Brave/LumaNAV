package com.example.core.cockpit

import org.junit.Assert.*
import org.junit.Test

class AdaptiveDashboardLayoutTest {
    @Test fun headUnitAndCompactWindowsKeepCompactLayout() {
        // Palm Bay reports 1280x800 at 288 dpi (1.8 px per dp).
        assertFalse(AdaptiveDashboardLayout.isExpanded(1280f / 1.8f, 800f / 1.8f))
        assertFalse(AdaptiveDashboardLayout.isExpanded(840f, 400f))
        assertFalse(AdaptiveDashboardLayout.isExpanded(Float.NaN, 800f))
    }

    @Test fun tabletUsesAvailableWindowInEitherOrientation() {
        assertTrue(AdaptiveDashboardLayout.isExpanded(1280f, 800f))
        assertTrue(AdaptiveDashboardLayout.isExpanded(800f, 1280f))
        assertFalse(AdaptiveDashboardLayout.isExpanded(599f, 1000f))
    }
}
