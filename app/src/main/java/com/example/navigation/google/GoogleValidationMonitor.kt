package com.example.navigation.google

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.data.sensor.PlatformLocationListener

/** Foreground, user-initiated GPS check; never retains or logs coordinates. */
internal class GoogleValidationMonitor(private val context: Context) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private var listener: PlatformLocationListener? = null
    private var generation = 0L
    private var fixAt: Long? = null
    private var accuracy: Float? = null
    private var state = "Not checked"

    @Suppress("DEPRECATION")
    fun start() {
        stop()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            state = "Precise location permission missing"
            return
        }
        val gps = manager ?: run { state = "Location service unavailable"; return }
        if (!runCatching { LocationManager.GPS_PROVIDER in gps.allProviders }.getOrDefault(false)) {
            state = "GPS provider unavailable"
            return
        }
        state = if (runCatching { gps.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false))
            "Waiting for GPS fix" else "GPS provider disabled"
        val ticket = generation
        val callback = PlatformLocationListener(onFix = { location ->
            if (ticket == generation) {
                val timestamp = location.elapsedRealtimeNanos / 1_000_000L
                if (location.isFromMockProvider) {
                    fixAt = null
                    accuracy = null
                    state = "Mock GPS fix ignored"
                } else if (GpsValidationPolicy.accept(location.latitude, location.longitude, false,
                        timestamp, SystemClock.elapsedRealtime(), fixAt)) {
                    fixAt = timestamp
                    accuracy = GpsValidationPolicy.accuracy(location.accuracy.takeIf { location.hasAccuracy() })
                }
            }
        }, onDisabled = {
            if (ticket == generation) {
                fixAt = null; accuracy = null; state = "GPS provider disabled"
            }
        }, onEnabled = {
            if (ticket == generation) {
                fixAt = null; accuracy = null; state = "Waiting for GPS fix"
            }
        })
        listener = callback
        try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, callback)
        } catch (_: SecurityException) {
            stop()
            state = "Location permission denied"
        } catch (_: RuntimeException) {
            stop()
            state = "GPS updates unavailable"
        }
    }

    fun describe(now: Long = SystemClock.elapsedRealtime()): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            return "Precise location permission missing"
        val time = fixAt ?: return state
        if (!GpsValidationPolicy.isFresh(time, now)) return "GPS fix stale"
        val precision = accuracy?.let { " · ±${it.toInt()} m reported accuracy" } ?: " · accuracy unknown"
        return "Fresh GPS fix · ${(now - time) / 1000}s old$precision"
    }

    fun stop() {
        ++generation
        listener?.let { callback -> runCatching { manager?.removeUpdates(callback) } }
        listener = null
        fixAt = null
        accuracy = null
        state = "Not checked"
    }
}
