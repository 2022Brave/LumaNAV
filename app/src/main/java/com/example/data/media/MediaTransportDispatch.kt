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
