package com.example.core.cockpit

/** Host publication represents native route data only. Loading explicitly replaces
 * old estimates when the phone cannot substantiate current guidance. */
internal sealed interface HostTripUpdate {
    data object Idle : HostTripUpdate
    data object Loading : HostTripUpdate
    data class Estimate(val destination: String, val remainingKm: Float,
        val minutes: Int, val etaLabel: String?) : HostTripUpdate {
        fun key(): List<Any?> = listOf(destination, (remainingKm * 10).toInt(), minutes, etaLabel)
    }
}

internal object HostTripPolicy {
    fun resolve(snapshot: CarProjectionSnapshot?): HostTripUpdate {
        if (snapshot == null || !snapshot.navigating || snapshot.route.size < 2)
            return HostTripUpdate.Idle
        val km = snapshot.remainingKm
        val minutes = snapshot.remainingMinutes
        val name = snapshot.destinationName?.takeIf { it.isNotBlank() }
        return if (snapshot.position != null && km != null && km.isFinite() && km > 0f &&
            minutes != null && minutes in 1..10080 && name != null)
            HostTripUpdate.Estimate(name, km, minutes, snapshot.eta)
        else HostTripUpdate.Loading
    }
}

/** Navigation ownership follows the connected session, not map screen visibility.
 * A failed host delivery is never cached as successful. */
internal class HostTripLifecycle(
    private val start: () -> Boolean,
    private val end: () -> Unit,
    private val publish: (HostTripUpdate) -> Boolean
) {
    private var started = false
    private var lastKey: Any? = null

    fun update(snapshot: CarProjectionSnapshot?) {
        val plan = HostTripPolicy.resolve(snapshot)
        if (plan == HostTripUpdate.Idle) {
            finish()
            return
        }
        if (!started) started = start()
        if (!started) return
        val key = if (plan is HostTripUpdate.Estimate) plan.key() else plan
        if (key != lastKey && publish(plan)) lastKey = key
    }

    fun finish() {
        if (started) end()
        started = false
        lastKey = null
    }
}
