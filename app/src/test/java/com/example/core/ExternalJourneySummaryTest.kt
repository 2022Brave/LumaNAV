package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalJourneySummaryTest {
    @Test fun explicitlyCategorizedNavigationNeedNotBeOngoing() {
        org.junit.Assert.assertTrue(LiveGoogleMapsSyncBridge.isNavigationCandidate(false, "navigation"))
        org.junit.Assert.assertTrue(LiveGoogleMapsSyncBridge.isNavigationCandidate(true, null))
        org.junit.Assert.assertFalse(LiveGoogleMapsSyncBridge.isNavigationCandidate(false, "promo"))
    }

    @Test fun arbitraryDistanceInPromotionDoesNotStartNavigation() {
        assertNull(LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze", "New places", "Cafe 2 km away"))
    }

    @Test fun wazeAndMapplsCanShareProviderSpecificGuidance() {
        assertEquals("Waze", LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "250 m", "Turn left", "ETA 14:25")?.providerLabel)
        assertEquals("Mappls", LiveGoogleMapsSyncBridge.parseNavigationNotification("com.mmi.maps",
            "Head west", "Continue on Main Road")?.providerLabel)
    }

    @Test fun convertsExplicitMilesWithoutUsingTurnDistance() {
        val guidance = LiveGoogleMapsSyncBridge.parseNavigationNotification(
            "com.google.android.apps.maps", "2 km", "Turn left onto NH 19",
            "34 min · 12 mi · ETA 14:25"
        )!!
        assertEquals("2 km", guidance.nextTurnDistanceLabel)
        assertEquals(19.312128f, guidance.remainingDistanceKm!!, 0.001f)
        assertEquals("14:25", guidance.etaTimeLabel)
    }

    @Test fun missingSummaryRemainsUnknownAndSecondTurnIsNotJourneyDistance() {
        val guidance = LiveGoogleMapsSyncBridge.parseNavigationNotification(
            "com.google.android.apps.maps", "2 km", "Turn left onto NH 19",
            bigText = "In 5 km turn right"
        )!!
        assertNull(guidance.remainingDistanceKm)
    }

    @Test fun secondaryLeftTurnCannotBecomeJourneyDistance() {
        val guidance = LiveGoogleMapsSyncBridge.parseNavigationNotification(
            "com.google.android.apps.maps", "2 km", "Turn right onto NH 19",
            bigText = "In 5 km turn left"
        )!!
        assertNull(guidance.remainingDistanceKm)
    }

    @Test fun collapsedSummaryIsNotMisreadAsNextTurn() {
        val guidance = LiveGoogleMapsSyncBridge.parseNavigationNotification(
            "com.google.android.apps.maps", "Turn left onto NH 19", "12 km left · ETA 14:25"
        )!!
        assertEquals("--", guidance.nextTurnDistanceLabel)
        assertEquals(12f, guidance.remainingDistanceKm!!, 0.001f)
        assertEquals("14:25", guidance.etaTimeLabel)
    }

    @Test fun actualDistanceLeftSummaryRemainsValid() {
        val guidance = LiveGoogleMapsSyncBridge.parseNavigationNotification(
            "com.google.android.apps.maps", "2 km", "Turn right onto NH 19",
            subText = "12 km left · ETA 14:25"
        )!!
        assertEquals(12f, guidance.remainingDistanceKm!!, 0.001f)
    }
}
