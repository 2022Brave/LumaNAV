package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class CockpitAccentContrastTest {
    @Test fun darkBlueRemainsLegible() {
        val blue = Color(0xFF17126A)
        val adjusted = readableCockpitAccent(blue)
        assertTrue(adjusted.luminance() >= 0.349f)
        assertTrue(adjusted.blue > adjusted.red)
    }
    @Test fun cyanIsPreservedAndHighContrastHasHigherFloor() {
        val cyan = Color(0xFF00D9F5)
        assertEquals(cyan, readableCockpitAccent(cyan))
        assertTrue(readableCockpitAccent(Color.Black, true).luminance() >= 0.559f)
    }
}
