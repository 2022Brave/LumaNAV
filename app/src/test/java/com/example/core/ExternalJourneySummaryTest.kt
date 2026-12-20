package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalJourneySummaryTest {
    @Test fun compactHoursAndMinutesAndDistance() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "Head northeast", "Continue on Main Road", "1h 05m · 59 km · 11:32 AM")!!
        assertEquals(65, g.remainingMinutes)
        assertEquals(59f, g.remainingDistanceKm!!, 0.001f)
        assertEquals("11:32 AM", g.etaTimeLabel)
    }

    @Test fun invalidEtaIsNotPresented() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "Turn left", "250 m", "ETA 25:99")!!
        assertNull(g.etaTimeLabel)
    }

    @Test fun multilineCurrentInstructionAndSummaryStaySeparate() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "Navigation", "250 m\nTurn left onto NH 19\n12 km left · ETA 14:25")!!
        assertEquals("250 m", g.nextTurnDistanceLabel)
        assertEquals("Turn left onto NH 19", g.turnInstruction)
        assertEquals(12f, g.remainingDistanceKm!!, 0.001f)
        assertEquals("14:25", g.etaTimeLabel)
    }

    @Test fun oversizedDurationDoesNotCrashParser() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "Turn left", "250 m", "999999999999999999999 min")!!
        assertNull(g.remainingMinutes)
    }

    @Test fun specificCollapsedTurnSupersedesGenericHeading() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "Head northeast", "50 m · Turn right onto Haridwar Main Rd", "ETA 19:49")!!
        assertEquals("50 m", g.nextTurnDistanceLabel)
        assertEquals("Turn right onto Haridwar Main Rd", g.turnInstruction)
    }
    @Test fun expandedCurrentTurnCanRecoverMissingPrimaryInstruction() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "Navigation", "ETA 19:49", bigText = "In 50 m turn right onto Main Road")!!
        assertEquals("50 m", g.nextTurnDistanceLabel)
        assertEquals("turn right onto Main Road", g.turnInstruction)
    }
    @Test fun laterExpandedStepDoesNotReplaceCollapsedTurn() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "2 km", "Turn left", bigText = "In 5 km turn right")!!
        assertEquals("2 km", g.nextTurnDistanceLabel)
        assertEquals("Turn left", g.turnInstruction)
    }
    @Test fun summaryOnlyDoesNotInventDirection() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "Navigation", "12 km left · ETA 14:25")!!
        assertEquals("--", g.nextTurnDistanceLabel)
        assertEquals("Waiting for instruction", g.turnInstruction)
    }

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

    @Test fun isolatedExpandedTurnDistanceIsNotJourneyDistance() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "200 m", "Turn right", subText = "ETA 14:25", bigText = "5 km")!!
        assertEquals("200 m", g.nextTurnDistanceLabel)
        assertEquals("14:25", g.etaTimeLabel)
        assertNull(g.remainingDistanceKm)
    }

    @Test fun explicitlyRemainingMetresAreConvertedButCompactDurationIsNotDistance() {
        val short = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.mmi.maps",
            "Turn left", "100 m", subText = "500 m remaining · ETA 14:25")!!
        assertEquals(.5f, short.remainingDistanceKm!!, .001f)
        val duration = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "Turn left", "100 m", subText = "1h 05m left")!!
        assertEquals(65, duration.remainingMinutes)
        assertNull(duration.remainingDistanceKm)
    }

    @Test fun actualDistanceLeftSummaryRemainsValid() {
        val guidance = LiveGoogleMapsSyncBridge.parseNavigationNotification(
            "com.google.android.apps.maps", "2 km", "Turn right onto NH 19",
            subText = "12 km left · ETA 14:25"
        )!!
        assertEquals(12f, guidance.remainingDistanceKm!!, 0.001f)
    }

    @Test fun ongoingAppPromotionsCannotTakeOverNavigation() {
        assertNull(LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "Take a survey", "Help us improve your navigation"))
        assertNull(LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "Continue setup", "Head to your profile"))
        assertNull(LiveGoogleMapsSyncBridge.parseNavigationNotification("com.mmi.maps",
            "2 km away", "Destination deals"))
    }

    @Test fun explicitNavigationCategoryRetainsUnknownProviderTextWithoutInventingTurn() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.mmi.maps",
            "Recalculating", "", explicitNavigationCategory = true)!!
        assertEquals("Waiting for instruction", g.turnInstruction)
        assertEquals("--", g.nextTurnDistanceLabel)
    }

    @Test fun corroboratedJourneySummaryDoesNotInventTurn() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "Trip", "15 min · 9 km · ETA 14:25")!!
        assertEquals("Waiting for instruction", g.turnInstruction)
        assertEquals(9f, g.remainingDistanceKm!!, 0.001f)
    }
    
    @Test fun exitAndRoundaboutInstructionsRemainUsable() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.mmi.maps",
            "300 m", "Take the 2nd exit")!!
        assertEquals("Take the 2nd exit", g.turnInstruction)
        assertEquals("300 m", g.nextTurnDistanceLabel)
    }
    @Test fun conflictingStandaloneDistancesDoNotInventTurnDistance() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.waze",
            "200 m", "Turn right\n500 m")!!
        assertEquals("Turn right", g.turnInstruction)
        assertEquals("--", g.nextTurnDistanceLabel)
    }

    @Test fun repeatedExpandedInstructionWithConflictingDistancesIsUncertain() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.mmi.maps",
            "Navigation", "Turn left", bigText = "200 m Turn left\n500 m Turn left")!!
        assertEquals("Turn left", g.turnInstruction)
        assertEquals("--", g.nextTurnDistanceLabel)
    }

    @Test fun oneCorroboratedDistanceRemainsAvailable() {
        val g = LiveGoogleMapsSyncBridge.parseNavigationNotification("com.google.android.apps.maps",
            "200 m", "Turn right\n200 m")!!
        assertEquals("200 m", g.nextTurnDistanceLabel)
    }
    @Test fun malformedOrAmbiguousNumericFieldsCannotBecomePartialTripValues() {
        assertNull(ExternalJourneyDuration.parse(listOf("1.5 h left")))
        assertNull(ExternalJourneyDuration.parse(listOf("1,250 min left")))
        assertNull(ExternalJourneyDuration.parse(listOf("-5 min")))
        assertNull(ExternalJourneyDistance.parse(listOf("1,234.5 km remaining")))
        assertNull(ExternalJourneyDistance.parse(listOf("1,234 km remaining")))
        assertNull(ExternalJourneyDistance.parse(listOf("-5 km remaining")))
        assertNull(ExternalJourneyDistance.parse(listOf("remaining distance -5 m")))
        assertEquals(.5f, ExternalJourneyDistance.parse(listOf("remaining distance - 500 m"))!!, .001f)
        assertEquals(2.5f, ExternalJourneyDistance.parse(listOf("2,5 km remaining"))!!, .001f)
        assertEquals(90, ExternalJourneyDuration.parse(listOf("1h 30m")))
    }
}
