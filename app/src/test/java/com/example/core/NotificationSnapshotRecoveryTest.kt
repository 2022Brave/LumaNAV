package com.example.core

import org.junit.Assert.*
import org.junit.Test

class NotificationSnapshotRecoveryTest {
    @Test fun firstFailureDoesNotClearGuidanceButRepeatedFailureWithdrawsCachedOnlyData() {
        val policy = NotificationSnapshotRecovery()
        val first = policy.onRead(succeeded = false, retry = false)
        assertFalse(first.discardUnconfirmed)
        assertEquals(750L, first.retryDelayMs!!)
        val failedRetry = policy.onRead(succeeded = false, retry = true)
        assertTrue(failedRetry.discardUnconfirmed)
        assertEquals(15_000L, failedRetry.retryDelayMs!!)
        val subsequent = policy.onRead(succeeded = false, retry = false)
        assertTrue(subsequent.discardUnconfirmed)
        assertEquals(15_000L, subsequent.retryDelayMs!!)
    }

    @Test fun successfulReadOrListenerResetRestartsGracePeriod() {
        val policy = NotificationSnapshotRecovery()
        policy.onRead(succeeded = false, retry = true)
        val recovered = policy.onRead(succeeded = true, retry = true)
        assertFalse(recovered.discardUnconfirmed)
        assertNull(recovered.retryDelayMs)
        assertEquals(750L, policy.onRead(succeeded = false, retry = false).retryDelayMs!!)
        policy.onRead(succeeded = false, retry = true)
        policy.reset()
        assertFalse(policy.onRead(succeeded = false, retry = false).discardUnconfirmed)
    }
}
