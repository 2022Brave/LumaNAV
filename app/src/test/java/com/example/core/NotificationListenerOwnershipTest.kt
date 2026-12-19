package com.example.core

import org.junit.Assert.*
import org.junit.Test

class NotificationListenerOwnershipTest {
    @Test fun oldCallbacksCannotClearReplacement() {
        val ownership = NotificationListenerOwnership<Any>()
        val first = Any()
        val second = Any()
        ownership.attach(first)
        ownership.attach(second)
        assertFalse(ownership.isCurrent(first))
        assertFalse(ownership.detach(first))
        assertTrue(ownership.isCurrent(second))
        assertTrue(ownership.detach(second))
        assertFalse(ownership.isCurrent(second))
        assertFalse(ownership.detach(second))
    }

    @Test fun reconnectIsThrottledAndRequiresPermission() {
        val policy = NotificationReconnectPolicy()
        assertFalse(policy.shouldRequest(false, false, 0L))
        assertTrue(policy.shouldRequest(true, false, 10L))
        assertFalse(policy.shouldRequest(true, false, 1000L))
        assertTrue(policy.shouldRequest(true, false, 30_010L))
        assertFalse(policy.shouldRequest(true, true, 31_000L))
        assertTrue(policy.shouldRequest(true, false, 31_001L))
        assertFalse(policy.shouldRequest(false, false, 31_002L))
        assertTrue(policy.shouldRequest(true, false, 31_003L))
    }
}
