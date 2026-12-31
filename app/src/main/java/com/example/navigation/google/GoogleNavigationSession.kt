package com.example.navigation.google

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Main-thread request ownership: late SDK callbacks must not restart a stopped trip. */
internal class GoogleNavigationSession {
    enum class Phase { IDLE, PREPARING, READY, GUIDING, ARRIVED, FAILED, STOPPED, CLOSED }
    var phase = Phase.IDLE
        private set
    private var generation = 0L

    fun begin(): Long? {
        if (phase == Phase.CLOSED || phase == Phase.GUIDING || phase == Phase.PREPARING || phase == Phase.READY) return null
        phase = Phase.PREPARING
        return ++generation
    }

    fun accepts(ticket: Long) = phase != Phase.CLOSED && ticket == generation

    fun acceptsPreparation(ticket: Long) = accepts(ticket) && phase == Phase.PREPARING

    fun routeReady(ticket: Long): Boolean {
        if (!acceptsPreparation(ticket)) return false
        phase = Phase.READY
        return true
    }

    fun start(): Boolean {
        if (phase != Phase.READY) return false
        phase = Phase.GUIDING
        return true
    }

    fun fail(ticket: Long): Boolean {
        if (!acceptsPreparation(ticket)) return false
        ++generation
        phase = Phase.FAILED
        return true
    }

    fun arrive(): Boolean {
        if (phase != Phase.GUIDING) return false
        ++generation
        phase = Phase.ARRIVED
        return true
    }

    fun stop() {
        ++generation
        if (phase != Phase.CLOSED) phase = Phase.STOPPED
    }

    fun close() {
        ++generation
        phase = Phase.CLOSED
    }

    companion object {
        fun validDestination(latitude: Double?, longitude: Double?) =
            latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite() &&
                latitude in -90.0..90.0 && longitude in -180.0..180.0
    }
}

/** Holds only an opaque token, never an Activity. Navigator is a process singleton. */
internal object GoogleNavigationLease {
    private var owner: Any? = null
    private val _active = MutableStateFlow(false)
    val active = _active.asStateFlow()
    fun acquire(token: Any): Boolean {
        if (owner != null && owner !== token) return false
        owner = token
        _active.value = true
        return true
    }
    fun owns(token: Any) = owner === token
    fun isUnowned() = owner == null
    fun release(token: Any) {
        if (owner === token) {
            owner = null
            _active.value = false
        }
    }
}
