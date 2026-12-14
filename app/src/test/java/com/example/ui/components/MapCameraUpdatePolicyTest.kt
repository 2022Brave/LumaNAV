package com.example.ui.components

import org.junit.Assert.*
import org.junit.Test

class MapCameraUpdatePolicyTest {
    @Test fun jitterIsSuppressedButMovementAndHeadingStillUpdate() {
        val policy = MapCameraUpdatePolicy()
        assertTrue(policy.shouldUpdate(27.0, 78.0, 359.0, false, false))
        assertFalse(policy.shouldUpdate(27.000001, 78.0, 1.0, false, false))
        assertTrue(policy.shouldUpdate(27.0001, 78.0, 1.0, false, false))
        assertTrue(policy.shouldUpdate(27.0001, 78.0, 20.0, false, false))
        assertTrue(policy.shouldUpdate(27.0001, 78.0, 20.0, true, false))
    }
    @Test fun changedFramingUpdatesEvenWithoutGpsMovement() {
        val policy = MapCameraUpdatePolicy()
        val profile = com.example.core.cockpit.NavigationFramingPolicy.Profile(16.2, 0.0, 0.0)
        assertTrue(policy.shouldUpdate(27.0, 78.0, 0.0, false, false, profile))
        assertFalse(policy.shouldUpdate(27.0, 78.0, 0.0, false, false, profile))
        assertTrue(policy.shouldUpdate(27.0, 78.0, 0.0, false, false, profile.copy(zoom = 17.0)))
    }
    @Test fun measuredCrawlCanAdvanceWithoutStationaryJitter() {
        val policy = MapCameraUpdatePolicy()
        assertTrue(policy.shouldUpdate(27.0, 78.0, 0.0, false, false))
        assertFalse(policy.shouldUpdate(27.000015, 78.0, 0.0, false, false))
        assertTrue(policy.shouldUpdate(27.000015, 78.0, 0.0, false, false, moving = true))
    }
    @Test fun ambientThresholdAndReset() {
        val policy = MapCameraUpdatePolicy()
        assertTrue(policy.shouldUpdate(27.0, 78.0, 0.0, false, true))
        assertFalse(policy.shouldUpdate(27.00003, 78.0, 10.0, false, true))
        assertTrue(policy.shouldUpdate(27.0001, 78.0, 10.0, false, true))
        policy.reset()
        assertTrue(policy.shouldUpdate(27.0001, 78.0, 10.0, false, true))
        assertFalse(policy.shouldUpdate(Double.NaN, 78.0, 0.0, false, true))
    }
    @Test fun automaticRetryIsBounded() {
        val budget = MapRecoveryBudget()
        assertTrue(budget.tryConsume())
        assertFalse(budget.tryConsume())
        budget.reset()
        assertTrue(budget.tryConsume())
    }
}
