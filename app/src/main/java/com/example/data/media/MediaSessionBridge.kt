package com.example.data.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.MediaMetadata
import android.media.AudioManager
import android.os.Build
import android.util.Log
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import java.util.concurrent.ConcurrentHashMap
import com.example.core.AuvionyxNotificationListener
import com.example.data.model.MediaAppSource
import com.example.data.model.MediaTrack
import com.example.data.model.ServiceAvailabilityState

private const val DEFAULT_ACCENT_ARGB = -16721419 // 0xFF00D9F5 (Electric Cyan)

data class MediaSessionBridgeStatus(
    val serviceState: ServiceAvailabilityState = ServiceAvailabilityState.API_UNAVAILABLE,
    val activeControllerPackage: String? = null,
    val hasNotificationListenerAccess: Boolean = false,
    val localSessionActive: Boolean = false
)

data class ExternalMediaSnapshot(
    val packageName: String,
    val source: MediaAppSource,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val positionSec: Int,
    val isPlaying: Boolean,
    val appLabel: String,
    val artwork: Bitmap?,
    val artworkAccentArgb: Int,
    val sessionToken: MediaSession.Token? = null,
    val mediaId: String? = null,
    val queueItemId: Long? = null,
    val positionKnown: Boolean = false,
    val canSeek: Boolean = false
)

/**
 * Genuine Android MediaSession integration layer backed by AuvionyxNotificationListener.
 * - Reads active external MediaControllers (Spotify, YouTube Music, system media players)
 *   via MediaSessionManager without mutating the user's selected source tab.
 * - Maintains an internal MediaSession for Auvionyx local playback when active.
 */
class MediaSessionBridge(private val context: Context) {

    private val appLabelCache = ConcurrentHashMap<String, String>()
    private var localSession: MediaSession? = null
    @Volatile private var selectedExternalController: MediaController? = null
    private data class ArtworkIdentity(val token: MediaSession.Token, val mediaId: String?,
        val title: String, val artist: String, val album: String, val queueId: Long?)
    private var artworkIdentity: ArtworkIdentity? = null
    private var cachedArtwork: Bitmap? = null
    private var cachedArtworkGeneration = -1
    private var cachedAccent = DEFAULT_ACCENT_ARGB

    init {
        runCatching {
            localSession = MediaSession(context, "LumaNAVMediaSession").apply {
                // Do not compete with external players for system media-key routing.
                isActive = false
            }
        }
    }

    fun hasNotificationListenerAccess(): Boolean {
        val enabled = runCatching {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            )
        }.getOrNull().orEmpty()
        val listener = ComponentName(context, AuvionyxNotificationListener::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == listener }
    }

    fun getActiveExternalController(): MediaController? {
        if (!hasNotificationListenerAccess()) {
            selectedExternalController = null
            return null
        }
        return runCatching {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val controllers = manager?.getActiveSessions(
                ComponentName(context, AuvionyxNotificationListener::class.java)
            )?.filter { it.packageName != context.packageName }.orEmpty()

            val owner = mediaKeyOwner(manager)
            // Capture one state per controller for this selection pass. A player
            // changing from playing to buffering mid-scan must not appear in
            // both lists (or neither), and repeated Binder reads are avoided.
            val states = controllers.map { it to playbackStateCode(it) }
            val playing = states.filter { it.second == PlaybackState.STATE_PLAYING }.map { it.first }
            val buffering = states.filter { it.second == PlaybackState.STATE_BUFFERING }.map { it.first }
            // A buffering player must not steal the displayed session from a
            // genuinely playing player, even when it last held the system key.
            fun preferred(candidates: List<MediaController>): MediaController? =
                candidates.firstOrNull { it.sessionToken == owner }
                    ?: candidates.firstOrNull { it.sessionToken == selectedExternalController?.sessionToken && hasTitle(it) }
                    ?: candidates.firstOrNull { hasTitle(it) }
                    ?: candidates.firstOrNull { it.sessionToken == selectedExternalController?.sessionToken }
                    ?: candidates.firstOrNull()
            val selected = preferred(playing) ?: preferred(buffering)
                ?: controllers.firstOrNull { it.sessionToken == owner && hasTitle(it) }
                ?: controllers.firstOrNull { it.sessionToken == selectedExternalController?.sessionToken && hasTitle(it) }
                ?: controllers.firstOrNull { hasTitle(it) }
                ?: controllers.firstOrNull()
            if (selected != null) {
                // An always-active local session can steal global media keys from the
                // external player even while its metadata is displayed in LumaNAV.
                localSession?.isActive = false
            }
            selected
        }.getOrNull()
    }

    private fun hasTitle(controller: MediaController): Boolean = runCatching {
        val metadata = controller.metadata
        !metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
            !metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank()
    }.getOrDefault(false)

    private fun playbackStateCode(controller: MediaController): Int? =
        runCatching { controller.playbackState?.state }.getOrNull()

    private fun mediaKeyOwner(manager: MediaSessionManager?): MediaSession.Token? =
        if (Build.VERSION.SDK_INT >= 33) runCatching { manager?.mediaKeyEventSession }.getOrNull() else null

    private fun sendVerifiedSystemKey(controller: MediaController, keyCode: Int): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        if (mediaKeyOwner(manager) != controller.sessionToken) return false
        val time = SystemClock.uptimeMillis()
        val down = runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_DOWN, keyCode, 0))
        }.isSuccess
        val up = runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(time, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, keyCode, 0))
        }.isSuccess
        // Do not dispatch a second skip if either half was delivered.
        return down || up
    }

    // Commands must target the session whose metadata was displayed, not the global
    // AudioManager owner (which may be another player). Never silently retarget a
    // command if the displayed session has disappeared.
    private fun displayedController(): MediaController? {
        if (!hasNotificationListenerAccess()) return null
        val displayed = selectedExternalController ?: return null
        return runCatching {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            manager?.getActiveSessions(ComponentName(context, AuvionyxNotificationListener::class.java))
                ?.firstOrNull { it.sessionToken == displayed.sessionToken }
        }.getOrNull()
    }

    private fun dispatchTransport(
        controller: MediaController,
        action: Long,
        keyCode: Int,
        command: (MediaController.TransportControls) -> Unit
    ): Boolean {
        if (controller.packageName == context.packageName) return false
        val actions = runCatching { controller.playbackState?.actions ?: 0L }.getOrDefault(0L)
        val combinedToggle = MediaTransportDispatch.usesCombinedToggle(actions, action)
        val fallbackKey = if (combinedToggle) KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE else keyCode
        val systemKey = fallbackKey
        return MediaTransportDispatch.sendForAction(actions, action,
            sendNotification = { MediaNotificationActions.send(controller.packageName, controller.sessionToken, action) },
            sendCommand = { runCatching { command(controller.transportControls) }.isSuccess },
            sendScopedKey = {
                val downTime = SystemClock.uptimeMillis()
                val down = runCatching {
                    controller.dispatchMediaButtonEvent(KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, fallbackKey, 0))
                }.getOrDefault(false)
                val up = runCatching {
                    controller.dispatchMediaButtonEvent(KeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, fallbackKey, 0))
                }.getOrDefault(false)
                // Some players act on key-up only. Never issue a second command if either event was accepted.
                down || up
            },
            sendVerifiedSystemKey = { sendVerifiedSystemKey(controller, systemKey) }
        ).also { delivered ->
            if (!delivered) Log.w("LumaNAVMedia", "No transport path accepted action $action")
        }
    }

    fun getExternalMediaSnapshot(): ExternalMediaSnapshot? = try {
        readExternalMediaSnapshot()
    } catch (e: RuntimeException) {
        // A vendor's malformed metadata must not cancel the periodic media observer.
        Log.w("LumaNAVMedia", "Unable to read external media snapshot", e)
        selectedExternalController = null
        artworkIdentity = null
        cachedArtwork = null
        cachedArtworkGeneration = -1
        null
    }

    private fun readExternalMediaSnapshot(): ExternalMediaSnapshot? {
        val controller = getActiveExternalController() ?: run {
            selectedExternalController = null
            artworkIdentity = null
            cachedArtwork = null
            cachedArtworkGeneration = -1
            return null
        }
        val metadata = runCatching { controller.metadata }.getOrNull()
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().takeUnless { it.isNullOrBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.trim().takeUnless { it.isNullOrBlank() }
            ?: "Media session"
        selectedExternalController = controller

        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim()
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim()
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.trim()
            ?: ""
        val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        // Zero means unknown; never manufacture a one-second duration.
        val durationSec = if (durationMs > 0L) (durationMs / 1000L).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt() else 0

        val pb = runCatching { controller.playbackState }.getOrNull()
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING
        val basePosMs = pb?.position ?: PlaybackState.PLAYBACK_POSITION_UNKNOWN
        val effectivePosMs = if (basePosMs >= 0L && pb?.state == PlaybackState.STATE_PLAYING && pb.lastPositionUpdateTime > 0L && pb.playbackSpeed.isFinite()) {
            val elapsed = (SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime).coerceAtLeast(0L)
            // A valid playback state can report one position for an entire track.
            // Only extrapolate forward when its timestamp and speed are usable.
            basePosMs + (elapsed * pb.playbackSpeed.coerceIn(0f, 8f)).toLong()
        } else {
            basePosMs
        }
        val positionSec = (effectivePosMs / 1000L).coerceIn(0L, if (durationSec > 0) durationSec.toLong() else Int.MAX_VALUE.toLong()).toInt()

        val mediaId = metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)?.takeIf { it.isNotBlank() }
        val queueItemId = pb?.activeQueueItemId?.takeUnless { it == MediaSession.QueueItem.UNKNOWN_ID.toLong() }
        val identity = if (title != "Media session") ArtworkIdentity(controller.sessionToken,
            mediaId, title, artist, album, queueItemId) else null
        val incomingArtwork = sequenceOf(MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON).mapNotNull { metadata?.getBitmap(it) }
            .firstOrNull { !it.isRecycled }
        val artwork = incomingArtwork ?: cachedArtwork?.takeIf {
            identity != null && identity == artworkIdentity && !it.isRecycled
        }
        artworkIdentity = identity
        val appLabel = appLabelCache.getOrPut(controller.packageName) {
            runCatching {
                val appInfo = context.packageManager.getApplicationInfo(controller.packageName, 0)
                context.packageManager.getApplicationLabel(appInfo).toString()
            }.getOrElse {
                controller.packageName.substringAfterLast('.')
                    .replaceFirstChar { character -> character.uppercase() }
            }
        }
        val artworkAccentArgb = if (artwork == null || artwork.isRecycled) {
            cachedArtwork = null
            cachedArtworkGeneration = -1
            DEFAULT_ACCENT_ARGB
        } else {
            if (cachedArtwork !== artwork || cachedArtworkGeneration != artwork.generationId) {
                cachedAccent = runCatching { sampleArtworkAccent(artwork) }.getOrDefault(DEFAULT_ACCENT_ARGB)
                cachedArtwork = artwork
                cachedArtworkGeneration = artwork.generationId
            }
            cachedAccent
        }

        val source = when {
            controller.packageName.contains("spotify", ignoreCase = true) -> MediaAppSource.SPOTIFY
            controller.packageName.contains("youtube", ignoreCase = true) -> MediaAppSource.YOUTUBE_MUSIC
            else -> MediaAppSource.LOCAL_PLAYER
        }

        return ExternalMediaSnapshot(
            packageName = controller.packageName,
            source = source,
            title = title,
            artist = artist,
            album = album,
            durationSec = durationSec,
            positionSec = positionSec,
            isPlaying = isPlaying,
            appLabel = appLabel,
            artwork = artwork?.takeUnless { it.isRecycled },
            artworkAccentArgb = artworkAccentArgb,
            sessionToken = controller.sessionToken,
            mediaId = mediaId,
            queueItemId = queueItemId,
            positionKnown = basePosMs >= 0L,
            canSeek = durationSec > 0 && ((pb?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L
        )
    }

    private fun sampleArtworkAccent(bitmap: Bitmap): Int {
        if (bitmap.width <= 0 || bitmap.height <= 0) return DEFAULT_ACCENT_ARGB
        val sample = Bitmap.createScaledBitmap(bitmap, 1, 1, true)
        val pixel = sample.getPixel(0, 0)
        if (sample !== bitmap) sample.recycle()
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(pixel, hsv)
        // Preserve the album's hue while keeping the accent vivid enough for glass UI.
        hsv[1] = hsv[1].coerceIn(0.38f, 0.88f)
        hsv[2] = hsv[2].coerceIn(0.58f, 0.96f)
        return AndroidColor.HSVToColor(hsv)
    }

    fun getBridgeStatus(useDisplayedSnapshot: Boolean = false): MediaSessionBridgeStatus {
        val hasListener = hasNotificationListenerAccess()
        val external = if (useDisplayedSnapshot) selectedExternalController.takeIf { hasListener } else getActiveExternalController()
        val state = when {
            external != null -> ServiceAvailabilityState.LIVE
            !hasListener -> ServiceAvailabilityState.PERMISSION_DENIED
            else -> ServiceAvailabilityState.LIVE
        }
        return MediaSessionBridgeStatus(
            serviceState = state,
            activeControllerPackage = external?.packageName,
            hasNotificationListenerAccess = hasListener,
            localSessionActive = localSession?.isActive == true
        )
    }

    fun publishLocalSessionState(track: MediaTrack, isPlaying: Boolean, positionSec: Int) {
        runCatching {
            val session = localSession ?: return
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, track.durationSec * 1000L)
                .build()
            session.isActive = true
            session.setMetadata(metadata)

            val stateCode = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO
            val playbackState = PlaybackState.Builder()
                .setActions(actions)
                .setState(stateCode, positionSec * 1000L, if (isPlaying) 1f else 0f)
                .build()
            session.setPlaybackState(playbackState)
        }
    }

    fun dispatchTransportPlayPause(currentlyPlaying: Boolean): Boolean {
        val controller = displayedController() ?: return false
        val state = runCatching { controller.playbackState?.state }.getOrNull()
        val shouldPause = if (state == null || state == PlaybackState.STATE_NONE || state == PlaybackState.STATE_CONNECTING)
            currentlyPlaying else state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        return if (shouldPause) {
            dispatchTransport(controller, PlaybackState.ACTION_PAUSE, KeyEvent.KEYCODE_MEDIA_PAUSE) { it.pause() }
        } else {
            dispatchTransport(controller, PlaybackState.ACTION_PLAY, KeyEvent.KEYCODE_MEDIA_PLAY) { it.play() }
        }
    }

    fun dispatchTransportNext(): Boolean {
        val controller = displayedController() ?: return false
        return dispatchTransport(controller, PlaybackState.ACTION_SKIP_TO_NEXT, KeyEvent.KEYCODE_MEDIA_NEXT) { it.skipToNext() }
    }

    fun dispatchTransportPrevious(): Boolean {
        val controller = displayedController() ?: return false
        return dispatchTransport(controller, PlaybackState.ACTION_SKIP_TO_PREVIOUS, KeyEvent.KEYCODE_MEDIA_PREVIOUS) { it.skipToPrevious() }
    }

    fun dispatchSeek(positionMs: Long): Boolean {
        val controller = displayedController() ?: return false
        return runCatching {
            val actions = controller.playbackState?.actions ?: 0L
            if (actions and PlaybackState.ACTION_SEEK_TO == 0L) return false
            val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            if (duration <= 0L) return false
            controller.transportControls.seekTo(positionMs.coerceIn(0L, duration))
            true
        }.getOrDefault(false)
    }

    fun tryLaunchSourceApp(source: MediaAppSource): Boolean {
        val pkg = when (source) {
            MediaAppSource.SPOTIFY -> "com.spotify.music"
            MediaAppSource.YOUTUBE_MUSIC -> "com.google.android.apps.youtube.music"
            MediaAppSource.LASTWAVE, MediaAppSource.LOCAL_PLAYER -> return true
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun release() {
        selectedExternalController = null
        cachedArtwork = null
        runCatching {
            localSession?.isActive = false
            localSession?.release()
            localSession = null
        }
    }
}
