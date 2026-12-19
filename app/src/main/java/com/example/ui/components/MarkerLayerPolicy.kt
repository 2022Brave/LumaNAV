package com.example.ui.components

internal enum class MarkerVisual { NONE, LIVE_ARROW, STALE_POSITION, ARROW_UNAVAILABLE }

/** A failed image registration must never silently turn live navigation into a dot. */
internal object MarkerLayerPolicy {
    fun visual(hasPosition: Boolean, live: Boolean, arrowReady: Boolean): MarkerVisual = when {
        !hasPosition -> MarkerVisual.NONE
        !live -> MarkerVisual.STALE_POSITION
        arrowReady -> MarkerVisual.LIVE_ARROW
        else -> MarkerVisual.ARROW_UNAVAILABLE
    }

    fun installWithFallback(primary: () -> Boolean, fallback: () -> Boolean): Boolean =
        runCatching(primary).getOrDefault(false) || runCatching(fallback).getOrDefault(false)
}
