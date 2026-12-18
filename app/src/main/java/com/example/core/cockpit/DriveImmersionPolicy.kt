package com.example.core.cockpit

/** Shared by every Drive layout and screen orientation; never depends on GPS
 * or speed. Active touch, overlays and non-Drive screens cancel the timer. */
internal object DriveImmersionPolicy {
    const val TIMEOUT_MS = 6_000L
    fun eligible(inDrive: Boolean, splash: Boolean, pointerDown: Boolean, overlayOpen: Boolean): Boolean =
        inDrive && !splash && !pointerDown && !overlayOpen
}
