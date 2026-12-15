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
                parseNotification(sbn.packageName, sbn.notification)?.copy(updatedAtMs = sbn.postTime)
                    ?.let { ExternalNavigationCandidate(sbn.key, it) }
            }.toList()
        val selected = ExternalNavigationSelection.select(candidates, selectedNavigationKey, postedKey)
        selectedNavigationKey = selected?.key
        _activeNavigation.value = selected?.navigation
        _mediaUpdatePulse.value = System.currentTimeMillis()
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
            extraLines = textLines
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
        extraLines: List<String> = emptyList()
    ): GoogleMapsLiveNavigation? {
        val provider = PROVIDERS[packageName] ?: return null
        val parts = (listOf(title, text, subText, bigText) + extraLines)
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
        if (parts.isEmpty()) return null

        val joined = parts.joinToString(" · ")
        val distanceRegex = Regex(
            """\b(\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft))\b""",
            RegexOption.IGNORE_CASE
        )
        val maneuverRegex = Regex(
            """\b(turn|slight|sharp|keep|bear|merge|exit|continue|head|roundabout|u-turn|make a|arrive|take|destination)\b""",
            RegexOption.IGNORE_CASE
        )
        val hasNavigationSignal = maneuverRegex.containsMatchIn(joined) ||
            GuidanceText.leadingDistance(title) != null || GuidanceText.leadingDistance(text) != null ||
            Regex("""\b(navigation|navigating|arrival|arriving|eta)\b""", RegexOption.IGNORE_CASE).containsMatchIn(joined)
        if (!hasNavigationSignal) return null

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
            ?: title.takeIf { it.isNotBlank() && !distanceRegex.matches(it) }
            ?: instruction

        val summarySignal = Regex("""\b(remaining|left|ETA|arrival|arriving|min|mins|minutes|hr|hrs|hours)\b""", RegexOption.IGNORE_CASE)
        val directionalSignal = Regex("""\b(turn|slight|sharp|keep|bear|merge|exit|continue|head|roundabout|u-turn|make a)\b""", RegexOption.IGNORE_CASE)
        val collapsedSummaries = listOf(title, text).flatMap { it.lineSequence().map(String::trim).toList() }.filter { line ->
            summarySignal.containsMatchIn(line) && !directionalSignal.containsMatchIn(line)
        }
        val summaryLines = (listOf(subText, bigText) + extraLines + collapsedSummaries)
            .flatMap { it.lineSequence().map(String::trim).toList() }
            .filter(String::isNotBlank).distinct()
            .filterNot { directionalSignal.containsMatchIn(it) }
        val timeSource = summaryLines.joinToString(" · ")
        val minuteMatches = Regex(
            """(\d+)\s*(?:min|mins|minutes)\b""",
            RegexOption.IGNORE_CASE
        ).findAll(timeSource).toList()
        val hourMatch = Regex(
            """(\d+)\s*(?:hr|hrs|hours)\b""",
            RegexOption.IGNORE_CASE
        ).find(timeSource)
        val remainingMinutes = when {
            hourMatch != null && minuteMatches.isNotEmpty() ->
                hourMatch.groupValues[1].toLongOrNull()?.takeIf { it in 0..168 }?.let { hours ->
                    minuteMatches.last().groupValues[1].toIntOrNull()?.takeIf { it in 0..59 }?.let { (hours * 60 + it).toInt() }
                }
            hourMatch != null -> hourMatch.groupValues[1].toIntOrNull()?.takeIf { it in 0..168 }?.times(60)
            minuteMatches.isNotEmpty() -> minuteMatches.last().groupValues[1].toIntOrNull()?.takeIf { it in 0..10080 }
            else -> null
        }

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
            .joinToString(" · ")
        val remainingKm = Regex(
            """\b(\d+(?:[.,]\d+)?)\s*(km|mi|miles?)\b""",
            RegexOption.IGNORE_CASE
        ).find(remainingSource)?.let { match ->
            val value = match.groupValues[1].replace(',', '.').toFloatOrNull()
            value?.takeIf { it.isFinite() && it >= 0f }?.let {
                if (match.groupValues[2].equals("km", ignoreCase = true)) it else it * 1.609344f
            }
        }

        val etaSource = summaryLines
            .firstOrNull {
                it.contains("ETA", ignoreCase = true) ||
                    Regex("""\b\d{1,2}:\d{2}(?:\s*[APap][Mm])?\b""").containsMatchIn(it)
            }.orEmpty()
        val etaTimeLabel = Regex(
            """\b(\d{1,2}:\d{2}(?:\s*[APap][Mm])?)\b"""
        ).find(etaSource)?.groupValues?.get(1)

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
    private fun refreshNotifications(posted: StatusBarNotification? = null, removedKey: String? = null) {
        runCatching { activeNotifications }.onSuccess { notifications ->
            val current = notifications.orEmpty()
                .filterNot { it.key == removedKey || it.key == posted?.key }
                .toMutableList()
            if (posted != null) current.add(posted)
            val snapshot = current.toTypedArray()
            MediaNotificationActions.update(snapshot)
            runCatching { LiveGoogleMapsSyncBridge.processActiveNotifications(snapshot, posted?.key) }
        }.onFailure {
            // A missing snapshot cannot be treated as a successful update.
            if (removedKey != null) LiveGoogleMapsSyncBridge.processActiveNotifications(emptyArray())
            else if (posted != null) LiveGoogleMapsSyncBridge.processActiveNotifications(arrayOf(posted), posted.key)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        LiveGoogleMapsSyncBridge.setListenerConnected(true)
        refreshNotifications()
    }

    override fun onListenerDisconnected() {
        MediaNotificationActions.clear()
        LiveGoogleMapsSyncBridge.setListenerConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refreshNotifications(posted = sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refreshNotifications(removedKey = sbn?.key)

    companion object {
        fun requestReconnectIfNeeded(context: Context) {
            if (LiveGoogleMapsSyncBridge.isNotificationAccessEnabled(context) &&
                !LiveGoogleMapsSyncBridge.isListenerConnected.value) {
                runCatching { requestRebind(ComponentName(context, AuvionyxNotificationListener::class.java)) }
            }
        }
    }

}
