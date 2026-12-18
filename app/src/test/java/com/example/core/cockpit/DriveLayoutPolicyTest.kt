package com.example.core.cockpit

import com.example.data.model.DriveLayoutStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class DriveLayoutPolicyTest {
    @Test fun everyPreviousPreferenceOpensGlass() {
        listOf(null, "PRECISION", "SPORT", "ARC", "HORIZON", "ZEN", "GLASS", "unknown").forEach {
            assertEquals(DriveLayoutStyle.GLASS, DriveLayoutStyle.fromStored(it))
        }
        assertEquals(1, DriveLayoutStyle.entries.size)
    }
}
