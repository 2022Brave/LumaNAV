package com.example.core

import org.junit.Assert.*
import org.junit.Test

class OtaDownloadPolicyTest {
    @Test fun providerFailureKeepsPersistedRequestAndNeverMakesItReady() {
        val state = OtaDownloadPolicy.evaluate(OtaTransferObservation.UNAVAILABLE, previousProgress = 62)
        assertTrue(state.keepRequest)
        assertTrue(state.downloading)
        assertFalse(state.ready)
        assertEquals(62, state.progress)
        // After process recreation, there may be no in-memory progress at all.
        assertTrue(OtaDownloadPolicy.evaluate(OtaTransferObservation.UNAVAILABLE).keepRequest)
    }

    @Test fun confirmedMissingAndFailedRequestsCanBeRetried() {
        for (observation in listOf(OtaTransferObservation.MISSING, OtaTransferObservation.FAILED)) {
            val state = OtaDownloadPolicy.evaluate(observation, previousProgress = 85)
            assertFalse(state.keepRequest)
            assertFalse(state.ready)
            assertFalse(state.downloading)
            assertEquals(0, state.progress)
        }
    }

    @Test fun successfulRequestMustHaveCompleteFile() {
        assertTrue(OtaDownloadPolicy.evaluate(OtaTransferObservation.COMPLETE, total = 100, fileBytes = 100).ready)
        for (length in listOf(0L, 99L, 101L)) {
            val state = OtaDownloadPolicy.evaluate(OtaTransferObservation.COMPLETE, total = 100, fileBytes = length)
            assertFalse(state.ready)
            assertFalse(state.keepRequest)
        }
        assertTrue(OtaDownloadPolicy.evaluate(OtaTransferObservation.COMPLETE, fileBytes = 100).ready)
        assertFalse(OtaDownloadPolicy.evaluate(OtaTransferObservation.COMPLETE).ready)
    }

    @Test fun activeOrPausedDoesNotBecomeReadyAtReportedTotal() {
        for (observation in listOf(OtaTransferObservation.ACTIVE, OtaTransferObservation.PAUSED)) {
            val state = OtaDownloadPolicy.evaluate(observation, bytes = 100, total = 100)
            assertTrue(state.keepRequest)
            assertTrue(state.downloading)
            assertFalse(state.ready)
            assertEquals(99, state.progress)
        }
    }

    @Test fun aProviderFailureCanRecoverToCompletedTransfer() {
        val waiting = OtaDownloadPolicy.evaluate(OtaTransferObservation.UNAVAILABLE, previousProgress = 100)
        assertFalse(waiting.ready)
        assertEquals(99, waiting.progress)
        val recovered = OtaDownloadPolicy.evaluate(OtaTransferObservation.COMPLETE, total = 300, fileBytes = 300)
        assertTrue(recovered.ready)
        assertEquals(100, recovered.progress)
    }
}
