package com.example.ui.components

import org.junit.Assert.*
import org.junit.Test

class MarkerLayerPolicyTest {
    @Test fun livePositionNeverUsesCircle() {
        assertEquals(MarkerVisual.LIVE_ARROW, MarkerLayerPolicy.visual(true, true, true))
        assertEquals(MarkerVisual.ARROW_UNAVAILABLE, MarkerLayerPolicy.visual(true, true, false))
        assertEquals(MarkerVisual.NONE, MarkerLayerPolicy.visual(false, true, true))
    }
    @Test fun onlyStalePositionUsesNeutralCircle() {
        assertEquals(MarkerVisual.STALE_POSITION, MarkerLayerPolicy.visual(true, false, true))
        assertEquals(MarkerVisual.STALE_POSITION, MarkerLayerPolicy.visual(true, false, false))
        assertEquals(MarkerVisual.NONE, MarkerLayerPolicy.visual(false, false, false))
    }
    @Test fun vectorFallbackRunsAfterFailedRegistration() {
        var attempts = 0
        assertTrue(MarkerLayerPolicy.installWithFallback({ error("image failed") }, { attempts++; true }))
        assertEquals(1, attempts)
        assertFalse(MarkerLayerPolicy.installWithFallback({ false }, { error("layer failed") }))
    }
    @Test fun successfulPrimaryNeverCreatesFallback() {
        assertTrue(MarkerLayerPolicy.installWithFallback({ true }, { error("not needed") }))
    }
}
