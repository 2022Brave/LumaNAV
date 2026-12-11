package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test

class RouteRetryPolicyTest {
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
}
