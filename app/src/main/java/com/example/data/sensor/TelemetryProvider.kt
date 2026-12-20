package com.example.data.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt
import java.util.ArrayDeque

data class LiveGpsReading(
    val speedKmh: Int,
    val bearingDeg: Int,
    val accuracyMeters: Float?,
    val latitude: Double,
    val longitude: Double,
    val isLastKnown: Boolean = false,
    val ageMillis: Long = 0L,
    val hasBearing: Boolean = false,
    val altitudeMeters: Double? = null,
    val reliableSpeed: Boolean = false,
    val fixElapsedMillis: Long = -1L
)

class TelemetryProvider(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun observeGpsLocation(): Flow<LiveGpsReading?> = callbackFlow {
        var lastAcceptedFixElapsedMillis = -1L
        var lastLiveFixElapsedMillis: Long? = null
        var lastFallbackFixElapsedMillis = -1L
        var lastTrustedPositionAt: Long? = null
        var lastReliableSpeedAt: Long? = null
        // Legacy continuous registration gets a full acquisition window before a restart.
        var lastRecoveryRequestAt: Long? = if (Build.VERSION.SDK_INT < 30) SystemClock.elapsedRealtime() else null
        var recoverySignal: CancellationSignal? = null
        val acceptedSpeedSamples = ArrayDeque<Float>(3)
        if (!hasLocationPermission()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        fun emitLocation(location: Location, isLastKnown: Boolean) {
            val fixElapsedMillis = location.elapsedRealtimeNanos / 1_000_000L
            val ageMillis = SystemClock.elapsedRealtime() - fixElapsedMillis
            val accuracy = if (location.hasAccuracy()) location.accuracy else null
            val fallback = isLastKnown || location.provider != LocationManager.GPS_PROVIDER
            if (fallback && !GpsReadingPolicy.shouldAcceptNetworkFallback(
                    lastLiveFixElapsedMillis, SystemClock.elapsedRealtime())) return
            if (fallback && fixElapsedMillis <= lastFallbackFixElapsedMillis) return
            if (!fallback && (fixElapsedMillis <= lastAcceptedFixElapsedMillis ||
                    !GpsReadingPolicy.isFreshLiveFix(false, ageMillis))) return
            if (!GpsReadingPolicy.isAcceptableFix(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = accuracy,
                    ageMillis = ageMillis,
                    isLastKnown = fallback
                )
            ) return

            if (fallback) {
                lastFallbackFixElapsedMillis = fixElapsedMillis
                acceptedSpeedSamples.clear()
            } else {
                if (GpsReadingPolicy.shouldResetSpeedSamples(lastAcceptedFixElapsedMillis, fixElapsedMillis))
                    acceptedSpeedSamples.clear()
                lastAcceptedFixElapsedMillis = fixElapsedMillis
                lastLiveFixElapsedMillis = fixElapsedMillis
                if (accuracy != null && accuracy.isFinite() && accuracy in 0f..35f) lastTrustedPositionAt = fixElapsedMillis
            }
            val measuredSpeedKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
            val speedAccuracy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && location.hasSpeedAccuracy())
                location.speedAccuracyMetersPerSecond else null
            val reliableSpeed = GpsReadingPolicy.isFreshLiveFix(fallback, ageMillis) &&
                GpsReadingPolicy.isReliableSpeed(location.hasSpeed(), measuredSpeedKmh, accuracy, speedAccuracy)
            if (reliableSpeed) lastReliableSpeedAt = fixElapsedMillis
            val speedKmh = if (!reliableSpeed || measuredSpeedKmh == 0f) {
                acceptedSpeedSamples.clear()
                0
            } else {
                acceptedSpeedSamples.addLast(measuredSpeedKmh)
                while (acceptedSpeedSamples.size > 3) acceptedSpeedSamples.removeFirst()
                GpsReadingPolicy.displaySpeed(acceptedSpeedSamples.average().toFloat())
            }
            val bearingAccuracy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && location.hasBearingAccuracy())
                location.bearingAccuracyDegrees else null
            val hasBearing = GpsReadingPolicy.isReliableBearing(location.hasBearing(), location.bearing, bearingAccuracy)
            trySend(
                LiveGpsReading(
                    speedKmh = speedKmh,
                    bearingDeg = if (hasBearing) location.bearing.roundToInt() else 0,
                    accuracyMeters = accuracy,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    isLastKnown = fallback,
                    ageMillis = ageMillis,
                    hasBearing = hasBearing,
                    altitudeMeters = if (location.hasAltitude() && location.altitude.isFinite()) location.altitude else null,
                    reliableSpeed = reliableSpeed,
                    fixElapsedMillis = fixElapsedMillis
                )
            )
        }

        // Separate registrations let legacy GPS recover without dropping network fallback.
        val listeners = mutableMapOf<String, PlatformLocationListener>()
        fun listenerFor(provider: String): PlatformLocationListener = listeners.getOrPut(provider) {
            PlatformLocationListener(
                onFix = { emitLocation(it, isLastKnown = false) },
                onDisabled = {
                    if (it == LocationManager.GPS_PROVIDER) {
                        val hadLive = lastLiveFixElapsedMillis != null
                        lastLiveFixElapsedMillis = null
                        lastTrustedPositionAt = null
                        lastReliableSpeedAt = null
                        acceptedSpeedSamples.clear()
                        if (hadLive) trySend(null)
                    }
                }
            )
        }

        // Register available providers even if disabled initially for recovery on enable.
        val providers = runCatching { locationManager.allProviders }.getOrDefault(emptyList())
            .filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }

        val registeredProviders = mutableSetOf<String>()
        fun registerProvider(provider: String, restart: Boolean = false) {
            val listener = listenerFor(provider)
            if (provider in registeredProviders) {
                if (!restart) return
                if (runCatching { locationManager.removeUpdates(listener) }.isFailure) return
                registeredProviders.remove(provider)
            }
            if (runCatching {
                locationManager.requestLocationUpdates(provider,
                    if (provider == LocationManager.GPS_PROVIDER) 1_000L else 5_000L,
                    if (provider == LocationManager.GPS_PROVIDER) 0f else 10f,
                    listener, Looper.getMainLooper())
            }.isSuccess) registeredProviders.add(provider)
        }
        if (providers.isNotEmpty()) {
            // A recent system-cached fix can center the map while fresh GPS is acquired.
            // It is explicitly marked as fallback and never reported as a live fix.
            val bestLastKnown = providers
                .mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
            bestLastKnown?.let { emitLocation(it, isLastKnown = true) }

            providers.forEach { registerProvider(it) }
        } else {
            trySend(null)
        }

        // Independent watchdog: callbacks can cease entirely in a tunnel or when GPS is disabled.
        val freshnessWatchdog = launch {
            while (true) {
                delay(1_000L)
                val now = SystemClock.elapsedRealtime()
                val last = lastLiveFixElapsedMillis
                if (last != null && GpsReadingPolicy.hasLiveFixExpired(last, now)) {
                    lastLiveFixElapsedMillis = null
                    acceptedSpeedSamples.clear()
                    trySend(null)
                }
                val gpsEnabled = runCatching {
                    locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                }.getOrDefault(false)
                val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
                val action = GpsReadingPolicy.recoveryAction(Build.VERSION.SDK_INT, now,
                    lastTrustedPositionAt, lastReliableSpeedAt, lastRecoveryRequestAt, gpsEnabled, fineGranted)
                if (action != GpsRecoveryAction.NONE) {
                    lastRecoveryRequestAt = now
                    if (action == GpsRecoveryAction.RESTART_CONTINUOUS) {
                        // API 28/29 do not expose getCurrentLocation. Restart just
                        // satellite updates, leaving network positions explicitly stale.
                        registerProvider(LocationManager.GPS_PROVIDER, restart = true)
                    } else if (Build.VERSION.SDK_INT >= 30) {
                        registerProvider(LocationManager.GPS_PROVIDER)
                        recoverySignal?.cancel()
                        val signal = CancellationSignal()
                        recoverySignal = signal
                        runCatching {
                            locationManager.getCurrentLocation(LocationManager.GPS_PROVIDER, signal, context.mainExecutor) { fix ->
                                if (!signal.isCanceled && fix != null) emitLocation(fix, isLastKnown = false)
                            }
                        }
                    }
                }
            }
        }
        awaitClose {
            recoverySignal?.cancel()
            freshnessWatchdog.cancel()
            listeners.values.forEach { runCatching { locationManager.removeUpdates(it) } }
        }
    }.flowOn(Dispatchers.Main.immediate)
}
