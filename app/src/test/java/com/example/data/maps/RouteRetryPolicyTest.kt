package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test

class RouteRetryPolicyTest {
    @Test fun allowsConfirmedEarlyWrongTurnAfterSuccess() {
        val policy = RouteRetryPolicy()
        policy.succeeded(1000)
        assertFalse(policy.tryStart(4999))
        assertTrue(policy.tryStart(5000))
        assertFalse(policy.tryStart(5001))
    }

    @Test fun backsOffAndCapsRetries() {
        val policy = RouteRetryPolicy()
        assertTrue(policy.tryStart(0))
        policy.failed(1000)
        assertFalse(policy.tryStart(15999))
        assertTrue(policy.tryStart(16000))
        policy.failed(16000)
        assertFalse(policy.tryStart(45999))
        assertTrue(policy.tryStart(46000))
        policy.failed(46000)
        assertTrue(policy.tryStart(106000))
        policy.failed(106000)
        assertFalse(policy.tryStart(225999))
        assertTrue(policy.tryStart(226000))
        policy.failed(226000)
        assertTrue(policy.tryStart(346000))
        policy.succeeded(346000)
        assertTrue(policy.tryStart(361000))
        policy.reset()
        assertTrue(policy.tryStart(361001))
    }

    @Test fun realReconnectCanRecoverFromBackoffWithoutRequestBursts() {
        val policy = RouteRetryPolicy()
        assertTrue(policy.tryStart(0))
        policy.failed(1000)
        assertTrue(policy.tryStart(16000))
        policy.failed(16500)
        assertFalse(policy.tryStart(22000, reconnected = true))
        assertFalse(policy.tryStart(31000)) // Ordinary provider failure keeps backoff.
        assertTrue(policy.tryStart(31000, reconnected = true))
        policy.failed(32000)
        assertFalse(policy.tryStart(40000, reconnected = true))
        assertTrue(policy.tryStart(46000, reconnected = true))
        policy.reset()
        assertTrue(policy.tryStart(46001))
    }
}
