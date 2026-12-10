package com.example.data.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTransportDispatchTest {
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
