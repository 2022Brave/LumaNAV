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
        val satelliteGate = SatelliteFixGate()
        var lastNetworkAttemptAt = SystemClock.elapsedRealtime()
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

        fun updateSatelliteAvailability(enabled: Boolean?) {
            val now = SystemClock.elapsedRealtime()
            when (satelliteGate.update(enabled, now)) {
                SatelliteTransition.DISABLED -> {
                    val hadLive = lastLiveFixElapsedMillis != null
                    recoverySignal?.cancel()
                    recoverySignal = null
                    lastLiveFixElapsedMillis = null
                    lastTrustedPositionAt = null
                    lastReliableSpeedAt = null
                    acceptedSpeedSamples.clear()
                    if (hadLive) trySend(null)
                }
                SatelliteTransition.REENABLED -> {
                    // Give a legacy GNSS receiver time to reacquire after a real toggle.
                    if (Build.VERSION.SDK_INT < 30) lastRecoveryRequestAt = now
                }
                SatelliteTransition.NONE -> Unit
            }
        }

        fun emitLocation(location: Location, isLastKnown: Boolean) {
            val fixElapsedMillis = location.elapsedRealtimeNanos / 1_000_000L
            val ageMillis = SystemClock.elapsedRealtime() - fixElapsedMillis
            val accuracy = if (location.hasAccuracy()) location.accuracy else null
            val fallback = isLastKnown || location.provider != LocationManager.GPS_PROVIDER
            if (fallback && !GpsReadingPolicy.shouldAcceptNetworkFallback(
                    lastLiveFixElapsedMillis, SystemClock.elapsedRealtime())) return
            if (fallback && fixElapsedMillis <= lastFallbackFixElapsedMillis) return
            if (!fallback && (!satelliteGate.accepts(fixElapsedMillis) || fixElapsedMillis <= lastAcceptedFixElapsedMillis ||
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
        // A removed/replaced listener cannot publish callbacks queued by old firmware.
        val listeners = mutableMapOf<String, PlatformLocationListener>()
        val providers = runCatching { locationManager.allProviders }.getOrDefault(emptyList())
            .filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
        fun enabled(provider: String): Boolean? =
            runCatching { locationManager.isProviderEnabled(provider) }.getOrNull()

        fun registerProvider(provider: String, restart: Boolean = false) {
            val previous = listeners[provider]
            if (previous != null) {
                if (!restart) return
                if (runCatching { locationManager.removeUpdates(previous) }.isFailure) return
                listeners.remove(provider)
            }
            lateinit var listener: PlatformLocationListener
            listener = PlatformLocationListener(
                onFix = { if (listeners[provider] === listener) emitLocation(it, isLastKnown = false) },
                onDisabled = {
                    if (listeners[provider] === listener && it == LocationManager.GPS_PROVIDER)
                        updateSatelliteAvailability(false)
                },
                onEnabled = {
                    if (listeners[provider] === listener && it == LocationManager.GPS_PROVIDER)
                        updateSatelliteAvailability(true)
                }
            )
            listeners[provider] = listener
            if (runCatching {
                locationManager.requestLocationUpdates(provider,
                    if (provider == LocationManager.GPS_PROVIDER) 1_000L else 5_000L,
                    if (provider == LocationManager.GPS_PROVIDER) 0f else 10f,
                    listener, Looper.getMainLooper())
            }.isFailure) {
                listeners.remove(provider)
                runCatching { locationManager.removeUpdates(listener) }
            }
        }
        updateSatelliteAvailability(enabled(LocationManager.GPS_PROVIDER))
        if (providers.isNotEmpty()) {
            // A recent system-cached fix can center the map while fresh GPS is acquired.
            // It is explicitly marked as fallback and never reported as a live fix.
            val cached = providers.mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
            selectUsableCachedLocation(cached, SystemClock.elapsedRealtime())?.let { emitLocation(it, isLastKnown = true) }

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
                val gpsEnabled = enabled(LocationManager.GPS_PROVIDER)
                updateSatelliteAvailability(gpsEnabled)
                // Failed OEM network registration is retried independently only when
                // satellite position is unavailable, at a bounded cadence.
                if (lastLiveFixElapsedMillis == null && LocationManager.NETWORK_PROVIDER !in listeners &&
                    GpsReadingPolicy.shouldRequestRecovery(now, null, lastNetworkAttemptAt)) {
                    lastNetworkAttemptAt = now
                    if (enabled(LocationManager.NETWORK_PROVIDER) == true && hasLocationPermission())
                        registerProvider(LocationManager.NETWORK_PROVIDER)
                }
                val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
                val action = GpsReadingPolicy.recoveryAction(Build.VERSION.SDK_INT, now,
                    lastTrustedPositionAt, lastReliableSpeedAt, lastRecoveryRequestAt, gpsEnabled == true, fineGranted)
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
                        val epoch = satelliteGate.requestEpoch()
                        runCatching {
                            locationManager.getCurrentLocation(LocationManager.GPS_PROVIDER, signal, context.mainExecutor) { fix ->
                                if (recoverySignal === signal && !signal.isCanceled && fix != null &&
                                    satelliteGate.accepts(fix.elapsedRealtimeNanos / 1_000_000L, epoch))
                                    emitLocation(fix, isLastKnown = false)
                            }
                        }
                    }
                }
            }
        }
        awaitClose {
            recoverySignal?.cancel()
            recoverySignal = null
            freshnessWatchdog.cancel()
            val activeListeners = listeners.values.toList()
            listeners.clear()
            activeListeners.forEach { runCatching { locationManager.removeUpdates(it) } }
        }
    }.flowOn(Dispatchers.Main.immediate)
}
