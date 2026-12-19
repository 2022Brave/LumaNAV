package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalTurnDistanceRecoveryTest {
    @Test fun expandedRepeatCanSupplyMissingPrimaryDistance() {
        val turn = ExternalTurnFields.resolve("Turn left", "", "Turn left in 80 m", emptyList())
        assertEquals("Turn left", turn.instruction)
        assertEquals("80 m", turn.distance)
    }
    @Test fun differentExpandedTurnCannotSupplyPrimaryDistance() {
        val turn = ExternalTurnFields.resolve("Turn left", "", "Turn right in 80 m", emptyList())
        assertEquals("Turn left", turn.instruction)
        assertNull(turn.distance)
    }
    @Test fun explicitTrailingDistanceIsParsed() {
        val turn = ExternalTurnFields.resolve("Turn right in 200 m", "", "", emptyList())
        assertEquals("Turn right", turn.instruction)
        assertEquals("200 m", turn.distance)
    }
    @Test fun summaryDoesNotBecomeTurnDistance() {
        val turn = ExternalTurnFields.resolve("Head northeast", "5 km remaining", "", emptyList())
        assertEquals("Head northeast", turn.instruction)
        assertNull(turn.distance)
    }
    @Test fun primaryTurnIsNotReplacedByLaterStep() {
        val turn = ExternalTurnFields.resolve("Turn left in 50 m", "", "Then turn right in 200 m", emptyList())
        assertEquals("Turn left", turn.instruction)
        assertEquals("50 m", turn.distance)
    }

    @Test fun fullUnitSuffixAndUnicodeDistanceAreHandled() {
        val turn = ExternalTurnFields.resolve("Turn left in 250\u202fmetres", "", "", emptyList())
        assertEquals("250 m", turn.distance)
        assertEquals("Turn left", turn.instruction)
    }
}
