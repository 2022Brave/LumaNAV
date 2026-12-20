package com.example.data.sensor

import android.location.Location
import android.location.LocationListener
import android.os.Bundle
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PlatformLocationListenerTest {
    @Suppress("DEPRECATION")
    @Test fun implementsAllAndroid9Callbacks() {
        var delivered: Location? = null
        var disabled: String? = null
        var enabled: String? = null
        val listener: LocationListener = PlatformLocationListener({ delivered = it }, { disabled = it }, { enabled = it })
        val fix = Location("gps")
        listener.onProviderEnabled("gps")
        assertEquals("gps", enabled)
        listener.onStatusChanged("gps", 2, Bundle())
        assertNull(delivered)
        listener.onLocationChanged(fix)
        assertSame(fix, delivered)
        listener.onProviderDisabled("gps")
        assertEquals("gps", disabled)
    }
}
