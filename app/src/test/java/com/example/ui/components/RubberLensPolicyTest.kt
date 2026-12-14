package com.example.ui.components

import org.junit.Assert.*
import org.junit.Test

class RubberLensPolicyTest {
    @Test fun settlesExactlyOnSelectedCell() {
        assertEquals(RubberLensBounds(3f, 3f), RubberLensPolicy.bounds(3f, 3f, 3, 6))
    }
    @Test fun stretchesInBothDirectionsButNeverSpansMultipleTabs() {
        val forward = RubberLensPolicy.bounds(4f, 0f, 5, 6)
        val backward = RubberLensPolicy.bounds(1f, 5f, 0, 6)
        assertEquals(4f, forward.end, 0.001f)
        assertEquals(1f, backward.start, 0.001f)
        assertTrue(forward.end - forward.start <= 0.621f)
        assertTrue(backward.end - backward.start <= 0.621f)
    }
    @Test fun clipsOvershootAndHandlesInvalidState() {
        assertEquals(RubberLensBounds(5f, 5f), RubberLensPolicy.bounds(9f, 8f, 5, 6))
        assertEquals(RubberLensBounds(0f, 0f), RubberLensPolicy.bounds(-1f, -3f, 0, 6))
        assertEquals(RubberLensBounds(2f, 2f), RubberLensPolicy.bounds(Float.NaN, Float.POSITIVE_INFINITY, 2, 6))
    }
}
