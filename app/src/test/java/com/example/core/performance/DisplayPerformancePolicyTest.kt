package com.example.core.performance

import org.junit.Assert.*
import org.junit.Test

class DisplayPerformancePolicyTest {
    private val current = DisplayModeSpec(1, 1080, 2400, 60f)
    private val modes = listOf(current, DisplayModeSpec(2, 1080, 2400, 120f),
        DisplayModeSpec(3, 1440, 3200, 120f), DisplayModeSpec(4, 1440, 3200, 60f))
    private fun decide(profile: PerformanceProfile, aod: Boolean = false, saver: Boolean = false,
        thermal: Int = 0, reduced: Boolean = false, available: List<DisplayModeSpec> = modes) =
        DisplayPerformancePolicy.decide(profile, current, available, aod, saver, thermal, reduced)

    @Test fun adaptiveRetainsResolutionAndRequestsFastestRefresh() {
        val result = decide(PerformanceProfile.ADAPTIVE)
        assertEquals(0, result.requestedModeId)
        assertEquals(120f, result.requestedHz, .01f)
        assertEquals(120, result.mapFps)
    }

    @Test fun adaptiveHighRefreshRequiresThermalEvidenceAndRespectsLimits() {
        assertEquals(60, decide(PerformanceProfile.ADAPTIVE, thermal = -1).mapFps)
        assertEquals(60, decide(PerformanceProfile.ADAPTIVE, reduced = true).mapFps)
        assertEquals(30, decide(PerformanceProfile.ADAPTIVE, thermal = 2).mapFps)
        assertEquals(30, decide(PerformanceProfile.ADAPTIVE, saver = true).mapFps)
        val constrained = DisplayPerformancePolicy.decide(PerformanceProfile.ADAPTIVE,
            current, modes, false, false, 0, false, deviceConstrained = true)
        assertEquals(30, constrained.mapFps)
    }

    @Test fun fractionalDisplayRatesDoNotLoseNominalFrame() {
        val fractional = DisplayModeSpec(5, 1080, 2400, 119.88f)
        assertEquals(120, decide(PerformanceProfile.MAXIMUM, available = listOf(fractional)).mapFps)
        val sixty = DisplayModeSpec(6, 1080, 2400, 59.94f)
        assertEquals(60, DisplayPerformancePolicy.decide(PerformanceProfile.ADAPTIVE, sixty,
            listOf(sixty), false, false, 0, false).mapFps)
    }
    @Test fun hostBudgetHonorsActualRefreshAndCriticalHeat() {
        assertEquals(60, DisplayPerformancePolicy.hostMapFps(59.94f, false, false, 0))
        assertEquals(24, DisplayPerformancePolicy.hostMapFps(24f, false, false, 0))
        assertEquals(30, DisplayPerformancePolicy.hostMapFps(120f, true, false, 0))
        assertEquals(30, DisplayPerformancePolicy.hostMapFps(120f, false, true, 0))
        assertEquals(20, DisplayPerformancePolicy.hostMapFps(120f, false, false, 4))
        assertEquals(20, DisplayPerformancePolicy.hostMapFps(null, true, false, 5))
    }
    @Test fun maximumRetainsHighMapFrameBudget() {
        assertEquals(120, decide(PerformanceProfile.MAXIMUM).mapFps)
    }

    @Test fun maximumPicksHighestResolutionAtEqualRefresh() {
        assertEquals(3, decide(PerformanceProfile.MAXIMUM).requestedModeId)
    }

    @Test fun maximumNeverInventsUnsupportedResolutionAndRefreshCombination() {
        val fastest = DisplayModeSpec(5, 1080, 2400, 144f)
        assertEquals(5, decide(PerformanceProfile.MAXIMUM, available = modes + fastest).requestedModeId)
    }

    @Test fun aodAndHeatOverrideMaximum() {
        for (result in listOf(decide(PerformanceProfile.MAXIMUM, aod = true),
            decide(PerformanceProfile.MAXIMUM, thermal = 3))) {
            assertEquals(0, result.requestedModeId)
            assertEquals(60f, result.requestedHz, .01f)
            assertEquals(30, result.mapFps)
            assertTrue(result.reduceMotion)
        }
    }

    @Test fun criticalHeatFurtherLimitsMapWithoutDisablingGuidance() {
        val result = decide(PerformanceProfile.MAXIMUM, thermal = 4)
        assertEquals(20, result.mapFps)
        assertTrue(result.reduceMotion)
        assertEquals(0, result.requestedModeId)
    }

    @Test fun batterySaverAndModerateHeatRespectSixtyHz() {
        assertEquals(30, decide(PerformanceProfile.MAXIMUM, saver = true).mapFps)
        assertEquals(30, decide(PerformanceProfile.MAXIMUM, thermal = 2).mapFps)
        assertTrue(decide(PerformanceProfile.MAXIMUM, thermal = 2).reduceMotion)
    }

    @Test fun singleModeAndInvalidStoredPreferenceAreSafe() {
        assertEquals(60f, decide(PerformanceProfile.ADAPTIVE, available = emptyList()).requestedHz, .01f)
        assertEquals(PerformanceProfile.ADAPTIVE, PerformanceProfile.fromStored("invalid"))
        assertTrue(decide(PerformanceProfile.ADAPTIVE, reduced = true).reduceMotion)
    }

    @Test fun unknownDisplayModesDoNotBypassThermalOrBatteryProtection() {
        val invalid = DisplayModeSpec(0, 0, 0, 0f)
        val result = DisplayPerformancePolicy.decide(PerformanceProfile.MAXIMUM, invalid, emptyList(),
            false, true, 2, false)
        assertEquals(30, result.mapFps)
        assertTrue(result.reduceMotion)
    }

    @Test fun efficiencyKeepsNativeResolutionAndLimitsMapWorkload() {
        val result = decide(PerformanceProfile.EFFICIENCY)
        assertEquals(0, result.requestedModeId)
        assertEquals(30, result.mapFps)
        assertTrue(result.reduceMotion)
    }
}
