package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapLifecycleBalanceTest {
    private val events = mutableListOf<String>()
    private val lifecycle = MapLifecycleBalance(
        { events.add("start") }, { events.add("resume") },
        { events.add("pause") }, { events.add("stop") }, { events.add("destroy") }
    )

    @Test fun removingForegroundMapBalancesNativeCallbacks() {
        lifecycle.start()
        lifecycle.resume()
        lifecycle.destroy()
        assertEquals(listOf("start", "resume", "pause", "stop", "destroy"), events)
    }

    @Test fun removingBackgroundMapDoesNotPauseOrStopTwice() {
        lifecycle.start()
        lifecycle.resume()
        lifecycle.pause()
        lifecycle.stop()
        lifecycle.destroy()
        assertEquals(listOf("start", "resume", "pause", "stop", "destroy"), events)
    }

    @Test fun lateEventsDoNotRestartDestroyedMap() {
        lifecycle.resume()
        lifecycle.destroy()
        lifecycle.start()
        lifecycle.resume()
        lifecycle.pause()
        lifecycle.stop()
        lifecycle.destroy()
        assertTrue(lifecycle.isDestroyed)
        assertEquals(listOf("start", "resume", "pause", "stop", "destroy"), events)
    }

    @Test fun backgroundAndResumeKeepMapAlive() {
        lifecycle.resume()
        lifecycle.stop()
        lifecycle.resume()
        assertFalse(lifecycle.isDestroyed)
        assertEquals(listOf("start", "resume", "pause", "stop", "start", "resume"), events)
    }

    @Test fun oldStyleCallbacksAreInvalidatedByRetryOrDisposal() {
        val gate = MapStyleRequestGate()
        val first = gate.begin()
        val retry = gate.begin()
        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(retry))
        gate.invalidate()
        assertFalse(gate.isCurrent(retry))
    }
}
