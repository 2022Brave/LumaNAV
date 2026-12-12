package com.example.data.maps

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager

internal fun hasValidatedInternet(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}.getOrDefault(false)

/** Ambient cache only. Does not prefetch an area, alter server cache headers,
 * or request any tiles not normally requested by MapLibre. */
internal object MapCacheConfiguration {
    const val CACHE_BYTES = 64L * 1024L * 1024L
    @Volatile var status: String = "Map cache: SDK default"
        private set
    private var initialized = false
    @Synchronized fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        runCatching {
            val app = context.applicationContext
            MapLibre.getInstance(app)
            status = "Map cache: configuring 64 MiB limit"
            OfflineManager.getInstance(app).setMaximumAmbientCacheSize(CACHE_BYTES,
                object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() { status = "Map cache: 64 MiB limit requested · configured" }
                    override fun onError(message: String) {
                        status = "Map cache: custom limit unavailable · SDK default"
                        Log.w("LumaNAVMap", "Ambient cache configuration unavailable")
                    }
                })
        }.onFailure {
            status = "Map cache: custom limit unavailable · SDK default"
            Log.w("LumaNAVMap", "Ambient cache configuration unavailable")
        }
    }
}
