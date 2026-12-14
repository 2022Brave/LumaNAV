package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassQualityPolicyTest {
    @Test fun flagshipOptical() {
        assertEquals(GlassQuality.OPTICAL, chooseGlassQuality(36, true, false, 0, false, 120))
    }
    @Test fun independentMapBudgetKeepsHighRefreshOptics() {
        assertEquals(GlassQuality.OPTICAL, chooseGlassQuality(36, true, false, 0, false, 60, 120f))
        assertEquals(GlassQuality.LAYERED, chooseGlassQuality(36, true, false, 0, false, 60, 60f))
        assertEquals(GlassQuality.FLAT, chooseGlassQuality(36, true, false, 0, false, 30, 120f))
    }
    @Test fun unknownThermalStateCannotEnableOpticalShader() {
        assertEquals(GlassQuality.LAYERED, chooseGlassQuality(36, true, false, -1, false, 120))
    }
    @Test fun legacyAndSoftwareFallback() {
        assertEquals(GlassQuality.LAYERED, chooseGlassQuality(30, true, false, 0, false, 120))
        assertEquals(GlassQuality.LAYERED, chooseGlassQuality(36, false, false, 0, false, 120))
    }
    @Test fun reducedWorkload() {
        assertEquals(GlassQuality.FLAT, chooseGlassQuality(36, true, true, 0, false, 120))
        assertEquals(GlassQuality.FLAT, chooseGlassQuality(36, true, false, 3, false, 120))
        assertEquals(GlassQuality.FLAT, chooseGlassQuality(36, true, false, 0, false, 30))
        assertEquals(GlassQuality.LAYERED, chooseGlassQuality(36, true, false, 2, false, 120))
        assertEquals(GlassQuality.LAYERED, chooseGlassQuality(36, true, false, 0, true, 120))
    }
}
