package com.example.core
import org.junit.Assert.*
import org.junit.Test

class ExternalNavigationSelectionTest {
    private fun candidate(key: String, instruction: String, time: Long) = ExternalNavigationCandidate(key,
        GoogleMapsLiveNavigation("", instruction, "--", "", null, null, null, time))
    @Test fun currentKeySurvivesUnrelatedSummaryRefresh() {
        val old = candidate("turn", "Turn right", 100)
        val summary = candidate("summary", "Waiting for instruction", 200)
        assertEquals(old, ExternalNavigationSelection.select(listOf(old, summary), "turn", "summary"))
    }
    @Test fun newlyPostedTurnWinsWithoutRollingBackToOlderNotification() {
        val old = candidate("old", "Head north", 100)
        val next = candidate("new", "Turn right", 200)
        assertEquals(next, ExternalNavigationSelection.select(listOf(old, next), "old", "new"))
        assertEquals(next, ExternalNavigationSelection.select(listOf(old, next), "new", "old"))
    }
    @Test fun changedCurrentKeyWithOnlySummaryClearsTurn() {
        val summary = candidate("turn", "Waiting for instruction", 300)
        val old = candidate("old", "Turn left", 100)
        assertEquals(summary, ExternalNavigationSelection.select(listOf(summary, old), "turn", "turn"))
    }
}
