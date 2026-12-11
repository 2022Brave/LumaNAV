package com.example.data.maps

import android.content.Context
import com.example.data.model.DestinationCandidate
import org.json.JSONObject

internal enum class JourneyPhase { ACTIVE, PAUSED, PIT_STOP_REACHED }

/** Destination intent only. No GPS trail or stale route geometry. */
internal data class JourneyCheckpoint(
    val destination: DestinationCandidate,
    val resumeDestination: DestinationCandidate?,
    val phase: JourneyPhase,
    val savedAtMillis: Long
) {
    companion object {
        fun isValidDestination(candidate: DestinationCandidate): Boolean =
            !candidate.isDemo && candidate.name.isNotBlank() &&
                candidate.latitude?.let { it.isFinite() && it in -90.0..90.0 } == true &&
                candidate.longitude?.let { it.isFinite() && it in -180.0..180.0 } == true
        fun decode(raw: String, now: Long): JourneyCheckpoint? = runCatching {
            val json = JSONObject(raw)
            if (json.optInt("schema") != 1) return null
            val timestamp = json.optLong("savedAt", -1L)
            if (timestamp <= 0 || timestamp > now || now - timestamp > 7 * 24 * 60 * 60 * 1000L) return null
            fun candidate(value: JSONObject): DestinationCandidate = DestinationCandidate(
                id = value.optString("id"), name = value.optString("name"),
                addressSummary = value.optString("address"), latitude = value.optDouble("lat"),
                longitude = value.optDouble("lon"), category = value.optString("category", "Geocoded Place")
            )
            val destination = candidate(json.getJSONObject("destination"))
            val resume = json.optJSONObject("resume")?.let(::candidate)
            val phase = JourneyPhase.valueOf(json.getString("phase"))
            if (!isValidDestination(destination) || (resume != null && !isValidDestination(resume)) ||
                (phase == JourneyPhase.PIT_STOP_REACHED && resume == null)) return null
            JourneyCheckpoint(destination, resume, phase, timestamp)
        }.getOrNull()
    }
    fun encode(): String {
        fun candidate(value: DestinationCandidate) = JSONObject().put("id", value.id).put("name", value.name)
            .put("address", value.addressSummary).put("lat", value.latitude).put("lon", value.longitude).put("category", value.category)
        return JSONObject().put("schema", 1).put("savedAt", savedAtMillis).put("phase", phase.name)
            .put("destination", candidate(destination)).put("resume", resumeDestination?.let(::candidate) ?: JSONObject.NULL).toString()
    }
}

internal class JourneyCheckpointStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lumanav_journey_checkpoint", Context.MODE_PRIVATE)
    fun read(now: Long = System.currentTimeMillis()): JourneyCheckpoint? {
        val raw = runCatching { prefs.getString("journey", null) }.getOrNull() ?: return null
        return JourneyCheckpoint.decode(raw, now) ?: run { clear(); null }
    }
    fun write(value: JourneyCheckpoint): Boolean = runCatching {
        if (!JourneyCheckpoint.isValidDestination(value.destination) ||
            value.resumeDestination?.let { !JourneyCheckpoint.isValidDestination(it) } == true) return false
        prefs.edit().putString("journey", value.encode()).commit()
    }.getOrDefault(false)
    fun clear(): Boolean = runCatching { prefs.edit().remove("journey").commit() }.getOrDefault(false)
}
