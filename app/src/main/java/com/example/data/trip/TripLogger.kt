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
 * It is finalized after 90 seconds below 5 km/h or when the owning ViewModel is cleared.
 */
class TripLogger(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("lumanav_trip_history", Context.MODE_PRIVATE)
    private val lock = Any()
    private var startedAt = 0L
    private var lastMovingAt = 0L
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

    fun onLocation(speedKmh: Int, latitude: Double, longitude: Double, isFreshLiveFix: Boolean, now: Long = System.currentTimeMillis()): TripLoggerSnapshot = synchronized(lock) {
        if (!isFreshLiveFix) {
            if (startedAt > 0L && now - lastMovingAt >= STOP_FINALIZE_MS) finishLocked(now)
            return@synchronized snapshotLocked(now)
        }

        if (startedAt == 0L && speedKmh > START_SPEED_KMH) {
            startedAt = now
            lastMovingAt = now
            lastFix = latitude to longitude
            distanceKm = 0.0
            topSpeedKmh = speedKmh
        } else if (startedAt > 0L) {
            if (speedKmh > STOP_SPEED_KMH) {
                lastMovingAt = now
                topSpeedKmh = max(topSpeedKmh, speedKmh)
            }
            val previous = lastFix
            if (previous != null) {
                val result = FloatArray(1)
                Location.distanceBetween(previous.first, previous.second, latitude, longitude, result)
                val deltaKm = result[0].toDouble() / 1000.0
                if (deltaKm in 0.001..0.20) distanceKm += deltaKm
            }
            lastFix = latitude to longitude
            if (speedKmh <= STOP_SPEED_KMH && now - lastMovingAt >= STOP_FINALIZE_MS) finishLocked(now)
        }
        snapshotLocked(now)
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
        lastMovingAt = 0L
        lastFix = null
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
        private const val STOP_FINALIZE_MS = 90_000L
        private const val MIN_SAVED_DISTANCE_KM = 0.05
        private const val MIN_SAVED_DURATION_SECONDS = 30L
        private const val MAX_HISTORY = 100
    }
}
