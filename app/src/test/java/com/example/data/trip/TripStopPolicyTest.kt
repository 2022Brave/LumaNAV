package com.example.data.trip

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripStopPolicyTest {
    @Test fun stopNeedsNinetySecondsOfDistinctReadings() {
        val policy = TripStopPolicy()
        for (t in 0L..80_000L step 10_000L) assertFalse(policy.update(true, t))
        assertFalse(policy.update(true, 80_000L))
        assertTrue(policy.update(true, 90_000L))
    }

    @Test fun missingFixAndMovementRestartStopEvidence() {
        val policy = TripStopPolicy()
        assertFalse(policy.update(true, 0L))
        assertFalse(policy.update(true, 10_000L))
        assertFalse(policy.update(true, 100_000L))
        for (t in 110_000L..180_000L step 10_000L) assertFalse(policy.update(true, t))
        policy.reset()
        assertFalse(policy.update(true, 190_000L))
        assertFalse(policy.update(false, 200_000L))
        assertFalse(policy.update(true, 210_000L))
    }

    @Test fun duplicateAndOutOfOrderReadingsCannotFinishTrip() {
        val policy = TripStopPolicy()
        assertFalse(policy.update(true, 100_000L))
        assertFalse(policy.update(true, 100_000L))
        assertFalse(policy.update(true, 90_000L))
        assertFalse(policy.update(true, 115_000L))
    }
}
