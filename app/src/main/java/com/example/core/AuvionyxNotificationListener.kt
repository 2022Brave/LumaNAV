package com.example.core

import android.app.Notification
import android.content.ComponentName
import com.example.data.maps.GuidanceText
import com.example.data.media.MediaNotificationActions
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Best-effort snapshot of navigation information exposed by a third-party navigation
 * app through its ongoing Android notification. Values are nullable when the provider
 * does not publish them; the app must never fill missing values with demo data.
 */
data class GoogleMapsLiveNavigation(
    val headline: String,
    val turnInstruction: String,
    val nextTurnDistanceLabel: String,
    val remainingSummary: String,
    val remainingMinutes: Int?,
    val remainingDistanceKm: Float?,
    val etaTimeLabel: String?,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val providerLabel: String = "Google Maps",
    val packageName: String = "com.google.android.apps.maps"
)

object LiveGoogleMapsSyncBridge {
    private val PROVIDERS = mapOf(
        "com.google.android.apps.maps" to "Google Maps",
        "com.waze" to "Waze",
        "com.mmi.maps" to "Mappls"
    )

    private val _isListenerConnected = MutableStateFlow(false)
    val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

    private val _activeNavigation = MutableStateFlow<GoogleMapsLiveNavigation?>(null)
    val activeNavigation: StateFlow<GoogleMapsLiveNavigation?> = _activeNavigation.asStateFlow()

    private val _mediaUpdatePulse = MutableStateFlow(0L)
    val mediaUpdatePulse: StateFlow<Long> = _mediaUpdatePulse.asStateFlow()

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        }.getOrNull().orEmpty()
        val listener = ComponentName(context, AuvionyxNotificationListener::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == listener }
    }

    internal fun setListenerConnected(connected: Boolean) {
        _isListenerConnected.value = connected
        if (!connected) {
            selectedNavigationKey = null
            _activeNavigation.value = null
        }
    }

    private var selectedNavigationKey: String? = null

    internal fun processActiveNotifications(notifications: Array<StatusBarNotification>?, postedKey: String? = null) {
        if (notifications == null) return
        val candidates = notifications
            .asSequence()
            .filter { sbn -> PROVIDERS.containsKey(sbn.packageName) &&
                isNavigationCandidate(sbn.isOngoing, sbn.notification.category) }
            .mapNotNull { sbn ->
                // One malformed vendor notification must not discard valid
                // guidance from a different provider in the same snapshot.
                runCatching {
                    parseNotification(sbn.packageName, sbn.notification)?.copy(updatedAtMs = sbn.postTime)
                        ?.let { ExternalNavigationCandidate(sbn.key, it) }
                }.getOrNull()
            }.toList()
        val selected = ExternalNavigationSelection.select(candidates, selectedNavigationKey, postedKey)
        selectedNavigationKey = selected?.key
        _activeNavigation.value = selected?.navigation
        // A sequence counter cannot conflate two updates from the same millisecond
        // or regress after the wall clock changes.
        _mediaUpdatePulse.value = _mediaUpdatePulse.value + 1L
    }

    internal fun isNavigationCandidate(ongoing: Boolean, category: String?): Boolean =
        ongoing || category == "navigation"

    internal fun parseNotification(
        packageName: String,
        notification: Notification?
    ): GoogleMapsLiveNavigation? {
        val extras = notification?.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val info = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras.getCharSequenceArray("android.textLines")
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }
            .orEmpty()

        return parseNavigationNotification(
            packageName = packageName,
            title = title,
            text = text,
            subText = subText,
            bigText = bigText,
            extraLines = textLines + listOf(info, summaryText),
            explicitNavigationCategory = notification?.category == "navigation"
        )
    }

    /**
     * Provider-agnostic parser for the navigation text exposed by Maps, Waze and Mappls.
     * Notification formats vary by app version and device language, so this intentionally
     * preserves raw text and only extracts fields that are clearly present.
     */
    fun parseNavigationNotification(
        packageName: String,
        title: String,
        text: String,
        subText: String = "",
        bigText: String = "",
        extraLines: List<String> = emptyList(),
        explicitNavigationCategory: Boolean = false
    ): GoogleMapsLiveNavigation? {
        val provider = PROVIDERS[packageName] ?: return null
        val parts = (listOf(title, text, subText, bigText) + extraLines)
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
        if (parts.isEmpty()) return null

        // Collapsed notification fields represent the primary turn. Expanded text may
        // contain a subsequent maneuver and must not replace an explicit primary one.
        val guidance = ExternalTurnFields.resolve(title, text, bigText, extraLines)
        val distanceLabel = guidance.distance ?: "--"
        val instruction = guidance.instruction ?: "Waiting for instruction"

        val roadMatch = Regex(
            """(?:onto|on|towards?|to)\s+(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(instruction)
        val headline = roadMatch?.groupValues?.get(1)?.trim()?.takeIf(String::isNotBlank)
            ?: title.takeIf { it.isNotBlank() && GuidanceText.withoutLeadingDistance(it).isNotBlank() }
            ?: instruction

        val summarySignal = Regex("""\b(remaining|left|ETA|arrival|arriving|min|mins|minutes|hr|hrs|hours)\b|\d\s*h(?:\s|\d|$)""", RegexOption.IGNORE_CASE)
        val directionalSignal = Regex("""\b(turn|slight|sharp|keep|bear|merge|exit|continue|head|roundabout|u-turn|make a|take|then)\b""", RegexOption.IGNORE_CASE)
        val collapsedSummaries = listOf(title, text).flatMap { it.lineSequence().map(String::trim).toList() }.filter { line ->
            summarySignal.containsMatchIn(line) && !directionalSignal.containsMatchIn(line)
        }
        val summaryLines = (listOf(subText, bigText) + extraLines + collapsedSummaries)
            .flatMap { it.lineSequence().map(String::trim).toList() }
            .filter(String::isNotBlank).distinct()
            .filterNot { directionalSignal.containsMatchIn(it) }
        val remainingMinutes = ExternalJourneyDuration.parse(summaryLines)

        // Do not mistake the next-turn distance for the whole-trip distance.
        val remainingSource = summaryLines
            .filter(String::isNotBlank)
            .filterNot { GuidanceText.withoutLeadingDistance(it).equals(instruction, ignoreCase = true) ||
                (distanceLabel != "--" && it.trim().equals(distanceLabel, ignoreCase = true)) }
            // Reject directional instructions even when they contain "left" or ETA.
            // Arrival and destination summaries may legitimately contain a trip distance.
            .filterNot { line ->
                Regex(
                    """\b(turn|slight|sharp|keep|bear|merge|exit|continue|head|roundabout|u-turn|make a)\b""",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(line)
            }
            // An isolated expanded distance can be a subsequent turn. Require
            // journey evidence in the same line before publishing total distance.
            .filter { line ->
                summarySignal.containsMatchIn(line) ||
                    Regex("""\b\d{1,2}:\d{2}(?:\s*[APap][Mm])?\b""").containsMatchIn(line)
            }
        val remainingKm = ExternalJourneyDistance.parse(remainingSource)

        val etaSource = summaryLines
            .firstOrNull {
                it.contains("ETA", ignoreCase = true) ||
                    Regex("""\b\d{1,2}:\d{2}(?:\s*[APap][Mm])?\b""").containsMatchIn(it)
            }.orEmpty()
        val etaTimeLabel = Regex(
            """\b(\d{1,2}:\d{2}(?:\s*[APap][Mm])?)\b"""
        ).find(etaSource)?.groupValues?.get(1)?.takeIf { label ->
            val hour = label.substringBefore(':').toIntOrNull()
            val minute = label.substringAfter(':').take(2).toIntOrNull()
            hour != null && minute != null && minute in 0..59 &&
                (if (label.endsWith("AM", true) || label.endsWith("PM", true)) hour in 1..12 else hour in 0..23)
        }

        // An ongoing Maps/Waze/Mappls notification is not necessarily navigation.
        // Require explicit maneuver/category or corroborating trip fields.
        val journeyFieldCount = listOf(remainingMinutes, remainingKm, etaTimeLabel).count { it != null }
        val navigationStatus = parts.any { it.equals("Navigation", true) || it.equals("Navigating", true) ||
            it.equals("Navigation in progress", true) || it.equals("Rerouting", true) }
        if (guidance.instruction == null && !explicitNavigationCategory &&
            journeyFieldCount < 2 && !(navigationStatus && journeyFieldCount >= 1)) return null

        val summary = summaryLines.firstOrNull(String::isNotBlank).orEmpty()

        return GoogleMapsLiveNavigation(
            headline = headline,
            turnInstruction = instruction,
            nextTurnDistanceLabel = distanceLabel,
            remainingSummary = summary,
            remainingMinutes = remainingMinutes,
            remainingDistanceKm = remainingKm,
            etaTimeLabel = etaTimeLabel,
            providerLabel = provider,
            packageName = packageName
        )
    }

    /** Kept for existing unit tests and callers that specifically parse Google Maps. */
    fun parseGoogleMapsNotificationText(
        title: String,
        text: String,
        subText: String = "",
        bigText: String = ""
    ): GoogleMapsLiveNavigation? = parseNavigationNotification(
        packageName = "com.google.android.apps.maps",
        title = title,
        text = text,
        subText = subText,
        bigText = bigText
    )
}

class AuvionyxNotificationListener : NotificationListenerService() {
    // NotificationListenerService delivers callbacks on the main thread. Retain
    // the last authoritative snapshot when a transient binder read fails.
    private val notificationCache = NotificationSnapshotCache<StatusBarNotification> { it.key }
    private val snapshotRecovery = NotificationSnapshotRecovery()
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var retryScheduled = false
    private val retrySnapshot = Runnable {
        retryScheduled = false
        if (ownership.isCurrent(this)) refreshNotifications(retry = true)
    }
    private fun refreshNotifications(posted: StatusBarNotification? = null, removedKey: String? = null, retry: Boolean = false) {
        if (!ownership.isCurrent(this)) return
        val fresh = runCatching { activeNotifications }.getOrNull()
        val recovery = snapshotRecovery.onRead(fresh != null, retry)
        if (fresh != null) {
            handler.removeCallbacks(retrySnapshot)
            retryScheduled = false
        } else if (!retryScheduled && LiveGoogleMapsSyncBridge.isListenerConnected.value) {
            // A degraded binder may recover without a new notification event.
            // Keep just one low-frequency retry outstanding; detach cancels it.
            recovery.retryDelayMs?.let { delay ->
                retryScheduled = handler.postDelayed(retrySnapshot, delay)
            }
        }
        val snapshot = notificationCache.update(fresh?.toList(), posted, removedKey,
            discardUnconfirmed = recovery.discardUnconfirmed)?.toTypedArray() ?: return
        MediaNotificationActions.update(snapshot)
        runCatching { LiveGoogleMapsSyncBridge.processActiveNotifications(snapshot, posted?.key) }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        handler.removeCallbacks(retrySnapshot)
        retryScheduled = false
        notificationCache.clear()
        snapshotRecovery.reset()
        ownership.attach(this)
        MediaNotificationActions.clear()
        LiveGoogleMapsSyncBridge.setListenerConnected(false)
        LiveGoogleMapsSyncBridge.setListenerConnected(true)
        refreshNotifications()
    }

    private fun detach() {
        handler.removeCallbacks(retrySnapshot)
        retryScheduled = false
        notificationCache.clear()
        snapshotRecovery.reset()
        // A replaced service can receive a late disconnect/destroy callback.
        if (ownership.detach(this)) {
            MediaNotificationActions.clear()
            LiveGoogleMapsSyncBridge.setListenerConnected(false)
        }
    }

    override fun onListenerDisconnected() {
        detach()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        detach()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refreshNotifications(posted = sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refreshNotifications(removedKey = sbn?.key)

    companion object {
        private val ownership = NotificationListenerOwnership<AuvionyxNotificationListener>()
        private val reconnectPolicy = NotificationReconnectPolicy()

        fun requestReconnectIfNeeded(context: Context) {
            if (reconnectPolicy.shouldRequest(
                    LiveGoogleMapsSyncBridge.isNotificationAccessEnabled(context),
                    LiveGoogleMapsSyncBridge.isListenerConnected.value,
                    android.os.SystemClock.elapsedRealtime())) {
                runCatching { requestRebind(ComponentName(context, AuvionyxNotificationListener::class.java)) }
            }
        }
    }

}
