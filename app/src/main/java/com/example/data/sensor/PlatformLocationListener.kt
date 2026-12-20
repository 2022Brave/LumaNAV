package com.example.data.sensor

import android.location.Location
import android.location.LocationListener
import android.os.Bundle

/** Android 9 and 10 require all LocationListener callbacks at runtime.
 * Newer Android supplies default implementations; relying on them can break older firmware. */
internal class PlatformLocationListener(
    private val onFix: (Location) -> Unit,
    private val onDisabled: (String) -> Unit,
    private val onEnabled: (String) -> Unit = {}
) : LocationListener {
    override fun onLocationChanged(location: Location) = onFix(location)
    override fun onProviderEnabled(provider: String) = onEnabled(provider)
    override fun onProviderDisabled(provider: String) = onDisabled(provider)
    @Deprecated("Legacy Android provider status callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
}
