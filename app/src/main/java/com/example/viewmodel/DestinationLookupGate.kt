package com.example.viewmodel

import com.example.data.model.ServiceAvailabilityState

/** Main-dispatcher ownership for asynchronous phone place lookups. Text equality
 * alone cannot distinguish two submissions of the same query. */
internal class DestinationLookupGate {
    data class Request internal constructor(val generation: Long, val query: String)
    private var generation = 0L
    fun begin(query: String): Request = Request(++generation, query.trim())
    fun invalidate() { generation++ }
    fun accepts(request: Request, currentQuery: String): Boolean =
        request.generation == generation && request.query == currentQuery.trim()
}

/** Search controls never erase the confirmed destination, route geometry or journey status. */
internal fun MapsAndPulseState.clearPlaceLookup(): MapsAndPulseState = copy(
    destinationQuery = "",
    destinationCandidates = emptyList(),
    destinationSearchState = null,
    destinationLookupMessage = null,
    isPitStopSearch = false
)

internal fun MapsAndPulseState.withLookupUnavailable(
    availability: ServiceAvailabilityState, reason: String
): MapsAndPulseState = copy(
    destinationSearchState = availability,
    destinationLookupMessage = reason,
    destinationCandidates = emptyList()
)
