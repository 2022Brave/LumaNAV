package com.example.data.maps

import com.example.data.model.DestinationCandidate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JourneyCheckpointTest {
    private val now = 1_800_000_000_000L
    private val destination = DestinationCandidate("a", "Destination", "Address", 27.0, 78.0)
    private val stop = DestinationCandidate("b", "Stop", "Address", 27.1, 78.1)
    @Test fun preservesPitStopAndPausedJourney() {
        for (phase in JourneyPhase.entries) {
            val value = JourneyCheckpoint(stop, destination, phase, now)
            assertEquals(value, JourneyCheckpoint.decode(value.encode(), now + 1))
        }
    }
    @Test fun expiredFutureCorruptAndInvalidRecordsAreRejected() {
        val value = JourneyCheckpoint(destination, null, JourneyPhase.PAUSED, now)
        assertNull(JourneyCheckpoint.decode(value.encode(), now - 1))
        assertNull(JourneyCheckpoint.decode(value.encode(), now + 8 * 86_400_000L))
        assertNull(JourneyCheckpoint.decode("{broken", now))
        assertFalse(JourneyCheckpoint.isValidDestination(destination.copy(latitude = 100.0)))
        assertFalse(JourneyCheckpoint.isValidDestination(destination.copy(isDemo = true)))
        assertNull(JourneyCheckpoint.decode(value.copy(phase = JourneyPhase.PIT_STOP_REACHED).encode(), now))
    }
}
