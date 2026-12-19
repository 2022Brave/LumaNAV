package com.example.data.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsReadingPolicyTest {
    @Test fun api28RestartsStaleSatelliteUpdatesWithoutNewPlatformApis() {
        assertEquals(GpsRecoveryAction.RESTART_CONTINUOUS,
            GpsReadingPolicy.recoveryAction(28, 31_000, null, null, null, true, true))
        assertEquals(GpsRecoveryAction.NONE,
            GpsReadingPolicy.recoveryAction(28, 31_000, 30_000, null, null, true, true))
        assertEquals(GpsRecoveryAction.NONE,
            GpsReadingPolicy.recoveryAction(28, 31_000, null, null, 10_000, true, true))
        assertEquals(GpsRecoveryAction.NONE,
            GpsReadingPolicy.recoveryAction(28, 31_000, null, null, null, false, true))
        assertEquals(GpsRecoveryAction.NONE,
            GpsReadingPolicy.recoveryAction(28, 31_000, null, null, null, true, false))
    }
    @Test fun modernGpsKeepsBoundedFreshFixRecoveryForMissingSpeed() {
        assertEquals(GpsRecoveryAction.REQUEST_FRESH_FIX,
            GpsReadingPolicy.recoveryAction(36, 31_000, 30_000, null, null, true, true))
        assertEquals(GpsRecoveryAction.NONE,
            GpsReadingPolicy.recoveryAction(36, 31_000, 30_000, 30_000, null, true, true))
    }

    @Test fun independentlyPreciseSpeedCanSurviveModeratePositionError() {
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 0f, 28f, 0.25f))
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 2f, 28f, 0.2f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 0f, 28f, 1f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 0f, 45f, 0.25f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(false, 0f, 28f, 0.25f))
    }

    @Test fun speedRecoveryContinuesWithAccuratePosition() {
        assertTrue(GpsReadingPolicy.needsRecovery(30_000L, 29_000L, null, null))
        assertFalse(GpsReadingPolicy.needsRecovery(30_000L, 29_000L, null, 25_000L))
        assertFalse(GpsReadingPolicy.needsRecovery(30_000L, 29_000L, 29_000L, null))
        assertEquals(1, GpsReadingPolicy.displaySpeed(0.2f))
        assertEquals(0, GpsReadingPolicy.displaySpeed(0f))
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 60f, 6f, 3f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 0f, 6f, 3f))
    }

    @Test fun accuratePositiveSpeedCanSurviveWeakPositionWithoutAuthorizingParkedState() {
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 45f, 77f, 0.8f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 0f, 77f, 0.8f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 0.2f, 77f, 0f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 45f, 77f, null))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 5f, 77f, 1.4f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 45f, 150f, 0.8f))
    }
    @Test fun recoveryRequestsAreBoundedAndStopAfterTrustedFix() {
        assertTrue(GpsReadingPolicy.shouldRequestRecovery(1000L, null, null))
        assertFalse(GpsReadingPolicy.shouldRequestRecovery(29999L, null, 1000L))
        assertTrue(GpsReadingPolicy.shouldRequestRecovery(31000L, null, 1000L))
        assertFalse(GpsReadingPolicy.shouldRequestRecovery(31000L, 30000L, null))
    }


    @Test fun missingOrUnreliableSpeedIsNotStationaryEvidence() {
        assertFalse(GpsReadingPolicy.isReliableSpeed(false,0f,5f,null))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true,0f,5f,Float.NaN))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true,0f,5f,4f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true,0f,null,null))
        assertTrue(GpsReadingPolicy.isReliableSpeed(true,0f,5f,1f))
    }

    @Test fun uncertainLowSpeedIsNotMotionEvidenceButAccurateCrawlIs() {
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 3f, 5f, 1f))
        assertFalse(GpsReadingPolicy.isReliableSpeed(true, 1f, 5f, null))
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 2f, 5f, 0.2f))
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 0f, 5f, 1f))
        assertTrue(GpsReadingPolicy.isReliableSpeed(true, 20f, 5f, 1f))
    }

    @Test
    fun rejectsInvalidCoordinatesAndPoorAccuracy() {
        assertFalse(GpsReadingPolicy.isAcceptableFix(91.0, 10.0, 5f, 0L, false))
        assertFalse(GpsReadingPolicy.isAcceptableFix(28.6, 181.0, 5f, 0L, false))
        assertFalse(GpsReadingPolicy.isAcceptableFix(0.0, 0.0, 5f, 0L, false))
        assertFalse(GpsReadingPolicy.isAcceptableFix(28.6, 77.2, 400f, 0L, false))
        assertTrue(GpsReadingPolicy.isAcceptableFix(28.6, 77.2, 25f, 0L, false))
    }

    @Test
    fun cachedFixHasShorterTrustWindowThanLiveProviderFix() {
        assertTrue(
            GpsReadingPolicy.isAcceptableFix(
                28.6, 77.2, 40f,
                GpsReadingPolicy.MAX_LAST_KNOWN_AGE_MILLIS,
                true
            )
        )
        assertFalse(
            GpsReadingPolicy.isAcceptableFix(
                28.6, 77.2, 40f,
                GpsReadingPolicy.MAX_LAST_KNOWN_AGE_MILLIS + 1L,
                true
            )
        )
        assertFalse(GpsReadingPolicy.isFreshLiveFix(isLastKnown = true, ageMillis = 0L))
        assertTrue(GpsReadingPolicy.isFreshLiveFix(isLastKnown = false, ageMillis = 2_000L))
        assertFalse(GpsReadingPolicy.isFreshLiveFix(isLastKnown = false, ageMillis = 20_000L))
    }

    @Test
    fun independentFreshnessWatchdogExpiresSilentGps() {
        assertFalse(GpsReadingPolicy.hasLiveFixExpired(1_000L, 11_000L))
        assertTrue(GpsReadingPolicy.hasLiveFixExpired(1_000L, 11_001L))
        assertTrue(GpsReadingPolicy.hasLiveFixExpired(2_000L, 1_000L))
        assertFalse(GpsReadingPolicy.hasLiveFixExpired(17_000L, 17_100L))
    }

    @Test fun networkCannotReplaceFreshSatelliteFix() {
        assertTrue(GpsReadingPolicy.shouldAcceptNetworkFallback(null, 2_000L))
        assertFalse(GpsReadingPolicy.shouldAcceptNetworkFallback(1_000L, 11_000L))
        assertTrue(GpsReadingPolicy.shouldAcceptNetworkFallback(1_000L, 11_001L))
    }

    @Test fun speedSmoothingNeverBridgesLongGapsOrOutOfOrderFixes() {
        assertTrue(GpsReadingPolicy.shouldResetSpeedSamples(-1L, 100L))
        assertFalse(GpsReadingPolicy.shouldResetSpeedSamples(100L, 1_100L))
        assertTrue(GpsReadingPolicy.shouldResetSpeedSamples(100L, 5_101L))
        assertTrue(GpsReadingPolicy.shouldResetSpeedSamples(100L, 99L))
    }

    @Test fun unreliableCourseCannotRotateTheVehicle() {
        assertTrue(GpsReadingPolicy.isReliableBearing(true, 90f, null))
        assertTrue(GpsReadingPolicy.isReliableBearing(true, 90f, 15f))
        assertFalse(GpsReadingPolicy.isReliableBearing(true, 90f, 90f))
        assertFalse(GpsReadingPolicy.isReliableBearing(true, 90f, Float.NaN))
        assertFalse(GpsReadingPolicy.isReliableBearing(false, 90f, 15f))
        assertFalse(GpsReadingPolicy.isReliableBearing(true, -20f, 15f))
    }

    @Test
    fun headingSmoothingUsesShortestArcAndHoldsWhileStationary() {
        assertEquals(356, GpsReadingPolicy.stabilizedHeading(350, 10, 60))
        assertEquals(350, GpsReadingPolicy.stabilizedHeading(350, 90, 0))
        assertEquals(4, GpsReadingPolicy.stabilizedHeading(10, 350, 60))
        assertEquals(65, GpsReadingPolicy.stabilizedHeading(0, 100, 30))
    }
}
