package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class CockpitOpticsBudgetTest {
    @Test fun boundedRefraction() {
        val optics = artworkOptics(1000f,300f,40f)
        assertTrue(optics.bendPx > 0f && optics.bendPx <= 14f)
        assertTrue(optics.chromaPx in 0f..1.6f)
        assertTrue(artworkLensAllowed(1000f,300f))
        assertFalse(artworkLensAllowed(1920f,1080f))
        assertFalse(artworkLensAllowed(Float.NaN,300f))
        assertFalse(artworkLensAllowed(1000f,10f))
        assertTrue(opticalLensAllowed(500f, 300f))
        assertFalse(opticalLensAllowed(1920f, 1080f))
    }
}
