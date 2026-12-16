package com.example.data.media

import android.media.session.PlaybackState

/** Choose a session-specific transport path without delivering a second command after acceptance. */
internal object MediaTransportDispatch {
    fun usesCombinedToggle(actions: Long, requestedAction: Long): Boolean {
        val playOrPause = requestedAction == PlaybackState.ACTION_PLAY ||
            requestedAction == PlaybackState.ACTION_PAUSE
        return playOrPause &&
            (actions and requestedAction) == 0L &&
            (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L
    }

    // Direct commands have no playback acknowledgement; retain the existing key path
    // when the player does not advertise the specific transport action.
    fun prefersMediaButton(actions: Long, requestedAction: Long): Boolean =
        (actions and requestedAction) == 0L

    /** Notification action is tied to the displayed token. Prefer an advertised
     * direct command; otherwise try a scoped key before the verified global owner.
     * A successful Binder call is acceptance, not a playback acknowledgement.
     */
    fun sendForAction(actions: Long, requestedAction: Long, sendNotification: () -> Boolean,
        sendCommand: () -> Boolean, sendScopedKey: () -> Boolean, sendVerifiedSystemKey: () -> Boolean): Boolean {
        if (sendNotification()) return true
        if (requestedAction == PlaybackState.ACTION_SKIP_TO_NEXT || requestedAction == PlaybackState.ACTION_SKIP_TO_PREVIOUS) {
            // Some players accept a Binder transport call but do not advance their queue.
            // The verified OS key owner is a stronger first path for physical skip semantics.
            // When the global owner cannot be verified (notably Android 11),
            // give the displayed session's own media-button callback priority.
            return sendVerifiedSystemKey() || sendScopedKey() || sendCommand()
        }
        return if (prefersMediaButton(actions, requestedAction)) {
            sendScopedKey() || sendVerifiedSystemKey() || sendCommand()
        } else {
            sendCommand() || sendScopedKey() || sendVerifiedSystemKey()
        }
    }

    fun sendCompatible(sendNotification: () -> Boolean, sendSystemKey: () -> Boolean, sendSession: () -> Boolean): Boolean =
        sendNotification() || sendSystemKey() || sendSession()

    fun send(
        preferMediaButton: Boolean,
        sendCommand: () -> Boolean,
        sendMediaButton: () -> Boolean
    ): Boolean = if (preferMediaButton) {
        sendMediaButton() || sendCommand()
    } else {
        sendCommand() || sendMediaButton()
    }
}
