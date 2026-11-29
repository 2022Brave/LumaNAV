package com.example.car

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * A process-local, single-consumer event queue.
 * Unlike a SharedFlow with no replay, commands survive until the navigation owner starts collecting.
 */
internal class CarNavigationEventQueue<T> {
    private val channel = Channel<T>(Channel.UNLIMITED)
    val events: Flow<T> = channel.receiveAsFlow()

    fun enqueue(event: T): Boolean = channel.trySend(event).isSuccess
}

/**
 * Process-local projection of phone navigation state for Android Auto.
 * The shared application ViewModel remains the single owner of GPS, search and route calculation.
 */
data class CarNavigationSnapshot(
    val isNavigating: Boolean = false,
    val isExternalNavigation: Boolean = false,
    val destinationName: String = "",
    val destinationLatLon: Pair<Double, Double>? = null,
    val navigationSource: String = "",
    val currentLocation: Pair<Double, Double>? = null,
    val routePoints: List<Pair<Double, Double>> = emptyList(),
    val headingDegrees: Int = 0,
    val nextTurnInstruction: String = "No active navigation",
    val nextTurnRoad: String = "",
    val nextTurnDistance: String = "--",
    val remainingDistanceKm: Float = 0f,
    val remainingMinutes: Int = 0,
    val etaTimeLabel: String = "--:--",
    val gpsAvailable: Boolean = false,
    val locationLabel: String = "Waiting for phone GPS"
)

/** In-process bridge; it never creates a second GPS or routing owner. */
object CarNavigationBridge {
    private val _snapshot = MutableStateFlow(CarNavigationSnapshot())
    val snapshot: StateFlow<CarNavigationSnapshot> = _snapshot.asStateFlow()

    private val stopNavigationQueue = CarNavigationEventQueue<Unit>()
    private val navigationIntentQueue = CarNavigationEventQueue<String>()
    val navigationIntents: Flow<String> = navigationIntentQueue.events
    val stopNavigationRequests: Flow<Unit> = stopNavigationQueue.events

    fun publish(snapshot: CarNavigationSnapshot) {
        _snapshot.value = snapshot
    }

    fun requestStopNavigation() {
        stopNavigationQueue.enqueue(Unit)
    }

    fun requestNavigationIntent(uri: String?) {
        if (!uri.isNullOrBlank()) navigationIntentQueue.enqueue(uri)
    }
}
