package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test

class SpeedNumeralSizingTest {
    @Test fun threeDigitsFitWithinRingBudget() {
        val size = fitSpeedNumerals(140f, 3, 1f, true)
        assertTrue(size * 3 * .70f <= 140f * .66f + .001f)
        assertTrue(size <= fitSpeedNumerals(140f, 2, 1f, true))
    }
    @Test fun compactAndLargeFontSettingsRespectInstrumentBounds() {
        assertTrue(fitSpeedNumerals(80f, 3, 1f, false) < fitSpeedNumerals(160f, 3, 1f, false))
        assertEquals(fitSpeedNumerals(100f, 3, 1f, true), fitSpeedNumerals(100f, 3, 2f, true)*2f, .001f)
        assertEquals(1f, fitSpeedNumerals(Float.NaN, 3, 1f, true), 0f)
    }
}
