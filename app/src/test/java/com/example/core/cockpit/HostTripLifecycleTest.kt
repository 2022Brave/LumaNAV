package com.example.core.cockpit

import org.junit.Assert.*
import org.junit.Test

class HostTripLifecycleTest {
    private val route = listOf(28.0 to 77.0, 28.01 to 77.0)
    private val fresh = CarProjectionSnapshot(true, "Valhalla", route.first(), 30, 24,
        "Turn left", "120 m", "14:25", 4.2f, route, 8, "Destination")

    @Test fun gpsLossClearsClusterEstimateAndRecoveryPublishesEvenIfDistanceUnchanged() {
        val sent = mutableListOf<HostTripUpdate>()
        var starts = 0
        var ends = 0
        val lifecycle = HostTripLifecycle({ starts++; true }, { ends++ }, { sent.add(it); true })
        lifecycle.update(fresh)
        lifecycle.update(fresh)
        lifecycle.update(fresh.copy(position = null))
        lifecycle.update(fresh.copy(position = null))
        lifecycle.update(fresh)
        assertEquals(1, starts)
        assertEquals(0, ends)
        assertEquals(listOf(HostTripPolicy.resolve(fresh), HostTripUpdate.Loading,
            HostTripPolicy.resolve(fresh)), sent)
        lifecycle.update(fresh.copy(navigating = false))
        lifecycle.finish()
        assertEquals(1, ends)
    }

    @Test fun waitingAndExternalGuidanceDoNotInventEstimatesOrClaimNavigation() {
        assertEquals(HostTripUpdate.Loading, HostTripPolicy.resolve(fresh.copy(remainingKm = null)))
        assertEquals(HostTripUpdate.Loading, HostTripPolicy.resolve(fresh.copy(remainingKm = Float.NaN)))
        assertEquals(HostTripUpdate.Loading, HostTripPolicy.resolve(fresh.copy(remainingMinutes = 0)))
        assertEquals(HostTripUpdate.Idle, HostTripPolicy.resolve(fresh.copy(route = emptyList())))
        assertEquals(HostTripUpdate.Idle, HostTripPolicy.resolve(null))
    }

    @Test fun changedEtaAndFailedDeliveryAreNotSuppressed() {
        var attempts = 0
        var updates = 0
        val lifecycle = HostTripLifecycle({ ++attempts >= 2 }, {}, { ++updates >= 2 })
        lifecycle.update(fresh) // Host start fails, no trip.
        assertEquals(0, updates)
        lifecycle.update(fresh) // Start succeeds, first delivery fails.
        lifecycle.update(fresh) // Retry succeeds.
        lifecycle.update(fresh) // Duplicate suppressed.
        assertEquals(2, updates)
        lifecycle.update(fresh.copy(eta = "14:26"))
        assertEquals(3, updates)
        lifecycle.finish() // Session disconnected or host requested stop.
        lifecycle.update(fresh)
        assertEquals(3, attempts)
        assertEquals(4, updates)
    }
}
