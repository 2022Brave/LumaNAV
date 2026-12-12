package com.example.data.trip

import android.content.Context
import android.location.Location
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

data class TripRecord(
    val id: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val distanceKm: Double,
    val durationSeconds: Long,
    val averageSpeedKmh: Double,
    val topSpeedKmh: Int
) {
    val dateLabel: String
        get() = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(startedAtMillis))
}

data class TripLoggerSnapshot(
    val isActive: Boolean = false,
    val distanceKm: Double = 0.0,
    val durationSeconds: Long = 0L,
    val averageSpeedKmh: Double = 0.0,
    val topSpeedKmh: Int = 0,
    val history: List<TripRecord> = emptyList()
)

/**
 * Lightweight local trip recorder. A trip starts only after a fresh GPS speed exceeds 15 km/h.
 * It is finalized after 90 seconds of distinct reliable stop readings or when the owning ViewModel is cleared.
 */
class TripLogger(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("lumanav_trip_history", Context.MODE_PRIVATE)
    private val lock = Any()
    private var startedAt = 0L
    private val stopPolicy = TripStopPolicy()
    private var lastFixElapsed: Long? = null
    private var lastFix: Pair<Double, Double>? = null
    private var distanceKm = 0.0
    private var topSpeedKmh = 0
    private var history = readHistory()

    fun snapshot(now: Long = System.currentTimeMillis()): TripLoggerSnapshot = synchronized(lock) {
        val duration = if (startedAt > 0L) ((now - startedAt) / 1000L).coerceAtLeast(0L) else 0L
        TripLoggerSnapshot(
            isActive = startedAt > 0L,
            distanceKm = distanceKm,
            durationSeconds = duration,
            averageSpeedKmh = if (duration > 0L) distanceKm * 3600.0 / duration else 0.0,
            topSpeedKmh = topSpeedKmh,
            history = history
        )
    }

    fun onLocation(speedKmh: Int, latitude: Double, longitude: Double, isFreshLiveFix: Boolean,
        reliableSpeed: Boolean, fixElapsedMillis: Long, now: Long = System.currentTimeMillis()): TripLoggerSnapshot = synchronized(lock) {
        if (!isFreshLiveFix || !reliableSpeed || speedKmh < 0 || fixElapsedMillis < 0L) {
            invalidateFixLocked()
            return@synchronized snapshotLocked(now)
        }
        val previousElapsed = lastFixElapsed
        if (previousElapsed != null && fixElapsedMillis <= previousElapsed) return@synchronized snapshotLocked(now)
        if (previousElapsed != null && fixElapsedMillis - previousElapsed > TripStopPolicy.MAX_FIX_GAP_MS) {
            invalidateFixLocked()
        }
        lastFixElapsed = fixElapsedMillis

        if (startedAt == 0L && speedKmh > START_SPEED_KMH) {
            startedAt = now
            lastFix = latitude to longitude
            distanceKm = 0.0
            topSpeedKmh = speedKmh
            stopPolicy.reset()
        } else if (startedAt > 0L) {
            if (speedKmh > STOP_SPEED_KMH) {
                topSpeedKmh = max(topSpeedKmh, speedKmh)
                lastFix?.let { previous ->
                    val result = FloatArray(1)
                    Location.distanceBetween(previous.first, previous.second, latitude, longitude, result)
                    val deltaKm = result[0].toDouble() / 1000.0
                    if (deltaKm in 0.001..0.20) distanceKm += deltaKm
                }
                lastFix = latitude to longitude
            } else {
                // Do not count parked GPS jitter as distance, or bridge a missing fix.
                lastFix = null
            }
            if (stopPolicy.update(speedKmh <= STOP_SPEED_KMH, fixElapsedMillis)) finishLocked(now)
        }
        snapshotLocked(now)
    }

    fun invalidateFix() = synchronized(lock) { invalidateFixLocked() }

    private fun invalidateFixLocked() {
        lastFix = null
        lastFixElapsed = null
        stopPolicy.reset()
    }

    fun finalizeActiveTrip(now: Long = System.currentTimeMillis()): TripLoggerSnapshot = synchronized(lock) {
        if (startedAt > 0L) finishLocked(now)
        snapshotLocked(now)
    }

    fun deleteTrip(id: String): List<TripRecord> = synchronized(lock) {
        history = history.filterNot { it.id == id }
        persistHistory()
        history
    }

    fun clearHistory(): List<TripRecord> = synchronized(lock) {
        history = emptyList()
        persistHistory()
        history
    }

    private fun finishLocked(now: Long) {
        if (startedAt == 0L) return
        val duration = ((now - startedAt) / 1000L).coerceAtLeast(1L)
        if (distanceKm >= MIN_SAVED_DISTANCE_KM && duration >= MIN_SAVED_DURATION_SECONDS) {
            val record = TripRecord(
                id = UUID.randomUUID().toString(),
                startedAtMillis = startedAt,
                endedAtMillis = now,
                distanceKm = distanceKm,
                durationSeconds = duration,
                averageSpeedKmh = distanceKm * 3600.0 / duration,
                topSpeedKmh = topSpeedKmh
            )
            history = (listOf(record) + history).take(MAX_HISTORY)
            persistHistory()
        }
        startedAt = 0L
        invalidateFixLocked()
        distanceKm = 0.0
        topSpeedKmh = 0
    }

    private fun snapshotLocked(now: Long): TripLoggerSnapshot {
        val duration = if (startedAt > 0L) ((now - startedAt) / 1000L).coerceAtLeast(0L) else 0L
        return TripLoggerSnapshot(
            isActive = startedAt > 0L,
            distanceKm = distanceKm,
            durationSeconds = duration,
            averageSpeedKmh = if (duration > 0L) distanceKm * 3600.0 / duration else 0.0,
            topSpeedKmh = topSpeedKmh,
            history = history
        )
    }

    private fun readHistory(): List<TripRecord> {
        val json = runCatching { JSONArray(preferences.getString(KEY_HISTORY, "[]")) }.getOrNull() ?: JSONArray()
        return buildList {
            for (index in 0 until json.length()) {
                val item = json.optJSONObject(index) ?: continue
                add(
                    TripRecord(
                        id = item.optString("id"),
                        startedAtMillis = item.optLong("startedAt"),
                        endedAtMillis = item.optLong("endedAt"),
                        distanceKm = item.optDouble("distanceKm"),
                        durationSeconds = item.optLong("durationSeconds"),
                        averageSpeedKmh = item.optDouble("averageSpeedKmh"),
                        topSpeedKmh = item.optInt("topSpeedKmh")
                    )
                )
            }
        }.filter { it.id.isNotBlank() }
    }

    private fun persistHistory() {
        val json = JSONArray()
        history.forEach { trip ->
            json.put(
                JSONObject()
                    .put("id", trip.id)
                    .put("startedAt", trip.startedAtMillis)
                    .put("endedAt", trip.endedAtMillis)
                    .put("distanceKm", trip.distanceKm)
                    .put("durationSeconds", trip.durationSeconds)
                    .put("averageSpeedKmh", trip.averageSpeedKmh)
                    .put("topSpeedKmh", trip.topSpeedKmh)
            )
        }
        preferences.edit().putString(KEY_HISTORY, json.toString()).apply()
    }

    companion object {
        private const val KEY_HISTORY = "completed_trips"
        private const val START_SPEED_KMH = 15
        private const val STOP_SPEED_KMH = 5
        private const val MIN_SAVED_DISTANCE_KM = 0.05
        private const val MIN_SAVED_DURATION_SECONDS = 30L
        private const val MAX_HISTORY = 100
    }
}
