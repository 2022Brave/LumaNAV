package com.example.navigation.google

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

/** Only user-selected input is retained. Never retain provider geometry, ETA or GPS history. */
internal data class GoogleTripInput(
    val title: String, val latitude: Double, val longitude: Double,
    val avoidTolls: Boolean, val avoidHighways: Boolean, val avoidFerries: Boolean,
    val savedAt: Long
) {
    fun isValid(now: Long): Boolean =
        GoogleNavigationSession.validDestination(latitude, longitude) &&
            title.length <= 512 && savedAt > 0L && savedAt <= now &&
            now - savedAt <= MAX_AGE_MS

    companion object {
        const val MAX_AGE_MS = 24 * 60 * 60 * 1000L
    }
}

/** Private no-backup storage. Expired, corrupt or future-dated inputs fail closed. */
internal class GoogleTripRecovery(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "google-trip-input.json"))

    fun read(now: Long = System.currentTimeMillis()): GoogleTripInput? = runCatching {
        val json = JSONObject(String(file.readFully(), Charsets.UTF_8))
        GoogleTripInput(json.getString("title"), json.getDouble("lat"), json.getDouble("lon"),
            json.getBoolean("tolls"), json.getBoolean("highways"), json.getBoolean("ferries"),
            json.getLong("savedAt")).takeIf { it.isValid(now) }
    }.getOrNull()

    fun write(input: GoogleTripInput): Boolean {
        if (!input.isValid(System.currentTimeMillis())) return false
        return runCatching {
            val bytes = JSONObject().put("title", input.title).put("lat", input.latitude)
                .put("lon", input.longitude).put("tolls", input.avoidTolls)
                .put("highways", input.avoidHighways).put("ferries", input.avoidFerries)
                .put("savedAt", input.savedAt).toString().toByteArray(Charsets.UTF_8)
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
                true
            } catch (e: Exception) {
                file.failWrite(stream)
                false
            }
        }.getOrDefault(false)
    }

    fun clear() { runCatching { file.delete() } }
}
