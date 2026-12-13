package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalJourneySummaryTest {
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
}
