package com.example.data.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTransportDispatchTest {
    @Test fun advertisedActionTargetsSessionBeforeSystemKey() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.sendForAction(PlaybackState.ACTION_PAUSE, PlaybackState.ACTION_PAUSE,
            { calls.add("notification"); false }, { calls.add("command"); true },
            { calls.add("scoped"); true }, { calls.add("system"); true }))
        assertEquals(listOf("notification", "command"), calls)
    }

    @Test fun skipUsesVerifiedOwnerBeforeScopedKeyOrDirectFallback() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.sendForAction(0L, PlaybackState.ACTION_SKIP_TO_NEXT,
            { calls.add("notification"); false }, { calls.add("command"); true },
            { calls.add("scoped"); false }, { calls.add("system"); true }))
        assertEquals(listOf("notification", "system"), calls)
    }

    @Test fun skipWithoutVerifiedOwnerUsesScopedKeyAndDoesNotDuplicate() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.sendForAction(PlaybackState.ACTION_SKIP_TO_PREVIOUS, PlaybackState.ACTION_SKIP_TO_PREVIOUS,
            { calls.add("notification"); false }, { calls.add("command"); true },
            { calls.add("scoped"); true }, { calls.add("system"); false }))
        assertEquals(listOf("notification", "system", "scoped"), calls)
    }

    @Test fun rejectedScopedSkipFallsBackToDirectCommand() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.sendForAction(PlaybackState.ACTION_SKIP_TO_NEXT, PlaybackState.ACTION_SKIP_TO_NEXT,
            { calls.add("notification"); false }, { calls.add("command"); true },
            { calls.add("scoped"); false }, { calls.add("system"); false }))
        assertEquals(listOf("notification", "system", "scoped", "command"), calls)
    }

    @Test fun tokenMatchedNotificationShortCircuitsAllOtherPaths() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.sendForAction(0L, PlaybackState.ACTION_PLAY,
            { calls.add("notification"); true }, { calls.add("command"); true },
            { calls.add("scoped"); true }, { calls.add("system"); true }))
        assertEquals(listOf("notification"), calls)
    }

    @Test fun compatibilityStopsAfterFirstAcceptedPath() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.sendCompatible({ calls.add("notification"); true },
            { calls.add("system"); true }, { calls.add("session"); true }))
        assertEquals(listOf("notification"), calls)
        calls.clear()
        assertTrue(MediaTransportDispatch.sendCompatible({ calls.add("notification"); false },
            { calls.add("system"); true }, { calls.add("session"); true }))
        assertEquals(listOf("notification", "system"), calls)
        calls.clear()
        assertFalse(MediaTransportDispatch.sendCompatible({ calls.add("notification"); false },
            { calls.add("system"); false }, { calls.add("session"); false }))
        assertEquals(listOf("notification", "system", "session"), calls)
    }

    @Test fun notificationLabelsMustBeExactTransportActions() {
        assertTrue(MediaNotificationActions.matches("Next track", PlaybackState.ACTION_SKIP_TO_NEXT))
        assertTrue(MediaNotificationActions.matches("PAUSE", PlaybackState.ACTION_PAUSE))
        assertFalse(MediaNotificationActions.matches("Play playlist", PlaybackState.ACTION_PLAY))
        assertFalse(MediaNotificationActions.matches("Next chapter and delete", PlaybackState.ACTION_SKIP_TO_NEXT))
        assertFalse(MediaNotificationActions.matches("Previous", PlaybackState.ACTION_SKIP_TO_NEXT))
    }

    @Test fun combinedPlayPauseIsRecognizedWithoutSeparateActions() {
        val toggle = PlaybackState.ACTION_PLAY_PAUSE
        assertTrue(MediaTransportDispatch.usesCombinedToggle(toggle, PlaybackState.ACTION_PLAY))
        assertTrue(MediaTransportDispatch.usesCombinedToggle(toggle, PlaybackState.ACTION_PAUSE))
        assertFalse(MediaTransportDispatch.usesCombinedToggle(toggle, PlaybackState.ACTION_SKIP_TO_NEXT))
        assertFalse(MediaTransportDispatch.usesCombinedToggle(toggle, PlaybackState.ACTION_SKIP_TO_PREVIOUS))
        assertFalse(MediaTransportDispatch.usesCombinedToggle(toggle or PlaybackState.ACTION_PLAY, PlaybackState.ACTION_PLAY))
        assertFalse(MediaTransportDispatch.usesCombinedToggle(0L, PlaybackState.ACTION_PLAY))
    }

    @Test fun unadvertisedActionsRetainMediaButtonFirst() {
        assertTrue(MediaTransportDispatch.prefersMediaButton(0L, PlaybackState.ACTION_SKIP_TO_NEXT))
        assertTrue(MediaTransportDispatch.prefersMediaButton(PlaybackState.ACTION_PLAY_PAUSE, PlaybackState.ACTION_PAUSE))
        assertFalse(MediaTransportDispatch.prefersMediaButton(PlaybackState.ACTION_SKIP_TO_NEXT, PlaybackState.ACTION_SKIP_TO_NEXT))
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.send(
            MediaTransportDispatch.prefersMediaButton(0L, PlaybackState.ACTION_SKIP_TO_PREVIOUS),
            { calls.add("command"); true },
            { calls.add("key"); true }
        ))
        assertEquals(listOf("key"), calls)
    }

    @Test fun directCommandDoesNotSendDuplicateKey() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.send(false, { calls.add("command"); true }, { calls.add("key"); true }))
        assertEquals(listOf("command"), calls)
    }

    @Test fun failedDirectCommandFallsBackToSessionKey() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.send(false, { calls.add("command"); false }, { calls.add("key"); true }))
        assertEquals(listOf("command", "key"), calls)
    }

    @Test fun combinedToggleDoesNotDispatchTwice() {
        val calls = mutableListOf<String>()
        assertTrue(MediaTransportDispatch.send(true, { calls.add("command"); true }, { calls.add("key"); true }))
        assertEquals(listOf("key"), calls)
    }

    @Test fun rejectedCombinedToggleFallsBackAndReportsFailure() {
        val calls = mutableListOf<String>()
        assertFalse(MediaTransportDispatch.send(true, { calls.add("command"); false }, { calls.add("key"); false }))
        assertEquals(listOf("key", "command"), calls)
    }
}
