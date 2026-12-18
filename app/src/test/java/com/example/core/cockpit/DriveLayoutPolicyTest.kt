package com.example.core.cockpit

import com.example.data.model.DriveLayoutStyle
import org.junit.Assert.*
import org.junit.Test

class DriveLayoutPolicyTest {
    @Test fun oldAndUnknownPreferencesKeepOriginalCockpit() {
        assertEquals(DriveLayoutStyle.PRECISION, DriveLayoutStyle.fromStored(null))
        assertEquals(DriveLayoutStyle.PRECISION, DriveLayoutStyle.fromStored("removed"))
        DriveLayoutStyle.entries.forEach { assertEquals(it, DriveLayoutStyle.fromStored(it.name)) }
    }
    @Test fun ordinaryPortraitAndLandscapeKeepEachSelectedLayout() {
        DriveLayoutStyle.entries.forEach {
            assertEquals(it, DriveLayoutPolicy.effective(it, 360f, 620f))
            assertEquals(it, DriveLayoutPolicy.effective(it, 740f, 300f))
        }
        assertTrue(DriveLayoutPolicy.sideBySide(true, 740f, 300f))
        assertFalse(DriveLayoutPolicy.sideBySide(false, 360f, 620f))
        assertFalse(DriveLayoutPolicy.sideBySide(true, 460f, 320f))
    }
    @Test fun compactHostUsesRibbonInsteadOfSqueezingLargePanels() {
        listOf(DriveLayoutStyle.ARC, DriveLayoutStyle.GLASS, DriveLayoutStyle.SPORT).forEach {
            assertEquals(DriveLayoutStyle.HORIZON, DriveLayoutPolicy.effective(it, 720f, 190f))
            assertEquals(DriveLayoutStyle.HORIZON, DriveLayoutPolicy.effective(it, 260f, 620f))
        }
        assertEquals(DriveLayoutStyle.ZEN, DriveLayoutPolicy.effective(DriveLayoutStyle.ZEN, 720f, 190f))
    }
    @Test fun sportAllocatesMoreInstrumentSpaceThanArc() {
        assertTrue(DriveLayoutPolicy.speedWidthFraction(DriveLayoutStyle.SPORT) >
            DriveLayoutPolicy.speedWidthFraction(DriveLayoutStyle.ARC))
    }
}
