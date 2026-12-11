package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassOpticsGeometryTest {
    @Test fun smallControlsKeepClearFace() {
        assertTrue(glassBevel(24f, 18f, 9f) <= 18f * 0.24f)
    }
    @Test fun largeSurfacesCapBevel() {
        assertEquals(24f, glassBevel(1000f, 800f, 400f), 0.001f)
    }
    @Test fun invalidGeometryIsSafe() {
        assertEquals(1f, glassBevel(Float.NaN, 20f, 8f), 0.001f)
        assertEquals(1f, glassBevel(0f, 20f, 8f), 0.001f)
    }
}
