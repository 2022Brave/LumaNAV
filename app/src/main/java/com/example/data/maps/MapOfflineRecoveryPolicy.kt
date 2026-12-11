package com.example.data.maps

/** No remote resources: this style can display only genuine route and position
 * overlays, never invented roads. The existing map attribution stays visible. */
internal const val ROUTE_ONLY_STYLE =
    """{"version":8,"name":"LumaNAV route only","sources":{},"layers":[{"id":"route-only-background","type":"background","paint":{"background-color":"#000000"}}]}"""

internal class MapOfflineRecoveryPolicy {
    private var wasOnline: Boolean? = null

    fun shouldUseFallback(styleLoaded: Boolean, hasError: Boolean, alreadyFallback: Boolean): Boolean =
        !styleLoaded && hasError && !alreadyFallback

    /** Initial connectivity is not a reconnect; one transition produces one retry. */
    fun onConnectivity(online: Boolean): Boolean {
        val restored = wasOnline == false && online
        wasOnline = online
        return restored
    }
}
