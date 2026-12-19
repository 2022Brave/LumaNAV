package com.example.viewmodel

import com.example.data.model.DestinationCandidate
import com.example.data.model.ServiceAvailabilityState
import org.junit.Assert.*
import org.junit.Test

class DestinationLookupGateTest {
    @Test fun newerQueryOwnsResultsEvenWhenProviderCompletesOutOfOrder() {
        val gate = DestinationLookupGate()
        val old = gate.begin("Delhi")
        val current = gate.begin("Dehradun")
        assertFalse(gate.accepts(old, "Dehradun"))
        assertFalse(gate.accepts(old, "Delhi"))
        assertTrue(gate.accepts(current, "Dehradun"))
    }

    @Test fun repeatedQueryCannotReviveEarlierSuggestion() {
        val gate = DestinationLookupGate()
        val suggestion = gate.begin("Coffee")
        val submit = gate.begin("Coffee")
        assertFalse(gate.accepts(suggestion, "Coffee"))
        assertTrue(gate.accepts(submit, " Coffee "))
        gate.invalidate()
        assertFalse(gate.accepts(submit, "Coffee"))
    }

    @Test fun changingTextInvalidatesResultEvenBeforeNextRequest() {
        val gate = DestinationLookupGate()
        val request = gate.begin("Fuel")
        assertFalse(gate.accepts(request, "Fuel station"))
    }

    private val destination = DestinationCandidate("end", "Haridwar", "Destination", 29.945, 78.164, "Place")
    private val result = DestinationCandidate("stop", "Stop", "Road", 29.5, 78.0, "Place")
    private val route = listOf(28.61 to 77.20, 29.945 to 78.164)
    private val trip = MapsAndPulseState(destinationQuery = "Fuel", destinationCandidates = listOf(result),
        confirmedDestination = destination, destinationLatLon = 29.945 to 78.164,
        isNavigating = true, routeRequested = true, routeOffline = true,
        routePolylineGeo = route, routeProgressFraction = .4, isPitStopSearch = true,
        destinationSearchMessage = "Offline · retained route")

    @Test fun clearingSearchKeepsActiveTripAndRouteRecoveryButClearsPitStopIntent() {
        val cleared = trip.clearPlaceLookup()
        assertEquals(trip.copy(destinationQuery = "", destinationCandidates = emptyList(),
            isPitStopSearch = false), cleared)
    }

    @Test fun failedLookupDoesNotRemoveDestinationOrOverwriteRouteStatus() {
        val failed = trip.withLookupUnavailable(ServiceAvailabilityState.OFFLINE, "Lookup offline")
        assertEquals(trip.copy(destinationCandidates = emptyList(),
            destinationSearchState = ServiceAvailabilityState.OFFLINE, destinationLookupMessage = "Lookup offline"), failed)
    }
}
