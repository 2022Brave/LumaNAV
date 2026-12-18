package com.example.car

import androidx.car.app.CarContext
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import com.example.core.cockpit.CarProjectionSnapshot
import com.example.core.cockpit.HostTripLifecycle
import com.example.core.cockpit.HostTripUpdate
import java.util.TimeZone

internal fun HostTripUpdate.Estimate.toTravelEstimate(): TravelEstimate =
    TravelEstimate.Builder(Distance.create(remainingKm.toDouble(), Distance.UNIT_KILOMETERS_P1),
        DateTimeWithZone.create(System.currentTimeMillis() + minutes * 60_000L, TimeZone.getDefault()))
        .setRemainingTimeSeconds(minutes * 60L).build()

/** Session-scoped cluster/HUD publisher, independent of the visible map surface. */
internal class HostTripPublisher(context: CarContext) {
    private val manager = runCatching { context.getCarService(NavigationManager::class.java) }.getOrNull()
    private var callbackRegistered = false
    private val lifecycle = HostTripLifecycle(
        start = {
            if (!callbackRegistered) registerCallback()
            callbackRegistered && runCatching { checkNotNull(manager).navigationStarted() }.isSuccess
        },
        end = { runCatching { manager?.navigationEnded() }; Unit },
        publish = { plan ->
            runCatching {
                val trip = when (plan) {
                    is HostTripUpdate.Estimate -> Trip.Builder().addDestination(
                        Destination.Builder().setName(plan.destination).build(), plan.toTravelEstimate()).build()
                    HostTripUpdate.Loading -> Trip.Builder().setLoading(true).build()
                    HostTripUpdate.Idle -> error("Idle trip must not be published")
                }
                checkNotNull(manager).updateTrip(trip)
            }.isSuccess
        }
    )
    private val callback = object : NavigationManagerCallback {
        override fun onStopNavigation() {
            try { PhoneNavigationOwner.stopNative() } finally { lifecycle.finish() }
        }
    }

    init { registerCallback() }

    private fun registerCallback() {
        val active = manager ?: return
        callbackRegistered = runCatching { active.setNavigationManagerCallback(callback) }.isSuccess
    }

    fun update(snapshot: CarProjectionSnapshot?) = lifecycle.update(snapshot)

    fun close() {
        lifecycle.finish()
        if (callbackRegistered) runCatching { manager?.clearNavigationManagerCallback() }
        callbackRegistered = false
    }
}
