package com.example.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutPolicyTest {
    @Test fun palmBayAndWideTabletUseThreeColumns() {
        assertEquals(3, HomeLayoutPolicy.columns(711))
        assertEquals(3, HomeLayoutPolicy.columns(1000))
        assertEquals(2, HomeLayoutPolicy.columns(599))
        assertEquals(3, HomeLayoutPolicy.columns(600))
    }

    @Test fun palmBayGridFitsTwoRowsWithoutShrinkingTouchTargets() {
        val height = HomeLayoutPolicy.cardHeight(711, 278)
        assertTrue(height >= 104)
        assertTrue(height * 2 + 12 <= 278)
    }

    @Test fun compactAndTallWindowsKeepSensibleBounds() {
        assertEquals(104, HomeLayoutPolicy.cardHeight(320, 180))
        assertEquals(190, HomeLayoutPolicy.cardHeight(1200, 1200))
        assertEquals(2, HomeLayoutPolicy.columns(360))
    }
}
