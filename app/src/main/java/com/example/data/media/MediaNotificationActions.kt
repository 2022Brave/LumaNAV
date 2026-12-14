package com.example.data.media

import android.app.Notification
import android.app.PendingIntent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.service.notification.StatusBarNotification
import java.util.Locale

/** Match the actual session token, package, action creator and unambiguous
 * playback label. Never invoke unrelated notification buttons. */
internal object MediaNotificationActions {
    private data class Entry(val pkg: String, val token: MediaSession.Token, val actions: List<Notification.Action>)
    @Volatile private var entries: List<Entry> = emptyList()

    @Suppress("DEPRECATION")
    fun update(notifications: Array<StatusBarNotification>?) {
        entries = notifications.orEmpty().mapNotNull { sbn ->
            runCatching {
                val notification = sbn.notification
                val token = notification.extras.getParcelable<MediaSession.Token>(Notification.EXTRA_MEDIA_SESSION)
                    ?: return@runCatching null
                Entry(sbn.packageName, token, notification.actions.orEmpty().toList())
            }.getOrNull()
        }
    }

    fun clear() { entries = emptyList() }

    fun matches(label: CharSequence?, action: Long): Boolean {
        val normalized = label?.toString()?.trim()?.lowercase(Locale.ROOT)
            ?.replace(Regex("[\\s_-]+"), " ") ?: return false
        return when (action) {
            PlaybackState.ACTION_PLAY -> normalized in setOf("play", "resume", "resume playback")
            PlaybackState.ACTION_PAUSE -> normalized in setOf("pause", "pause playback")
            PlaybackState.ACTION_SKIP_TO_NEXT -> normalized in setOf("next", "next track", "next song", "skip next", "skip to next", "skip to next track", "skip to next song", "next media")
            PlaybackState.ACTION_SKIP_TO_PREVIOUS -> normalized in setOf("previous", "previous track", "previous song", "skip previous", "skip to previous", "skip to previous track", "skip to previous song", "previous media", "prev", "prev track")
            else -> false
        }
    }

    fun send(pkg: String, token: MediaSession.Token, action: Long): Boolean {
        val candidates = entries.filter { it.pkg == pkg && it.token == token }
            .flatMap { it.actions }
            .filter { matches(it.title, action) }
            .mapNotNull { it.actionIntent }
            .filter { it.creatorPackage == pkg }
            .distinct()
        val intent = candidates.singleOrNull() ?: return false
        return try {
            intent.send()
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
