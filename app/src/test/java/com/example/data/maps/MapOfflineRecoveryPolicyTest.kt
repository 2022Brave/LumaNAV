package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
class MapOfflineRecoveryPolicyTest {
    @Test fun fallbackOnlyForUnloadedFailedRemoteStyle() {
        val p = MapOfflineRecoveryPolicy()
        assertFalse(p.shouldUseFallback(true,true,false))
        assertFalse(p.shouldUseFallback(false,false,false))
        assertFalse(p.shouldUseFallback(false,true,true))
        assertTrue(p.shouldUseFallback(false,true,false))
    }
    @Test fun reconnectIsEdgeTriggered() {
        val p = MapOfflineRecoveryPolicy()
        assertFalse(p.onConnectivity(true))
        assertFalse(p.onConnectivity(false))
        assertFalse(p.onConnectivity(false))
        assertTrue(p.onConnectivity(true))
        assertFalse(p.onConnectivity(true))
        assertFalse(p.onConnectivity(false))
        assertTrue(p.onConnectivity(true))
    }
    @Test fun reconnectWaitsForResumedFallbackAndIsConsumedOnce() {
        val p = MapOfflineRecoveryPolicy()
        p.onConnectivity(false)
        p.onConnectivity(true)
        assertFalse(p.consumeReconnect(true,false,true))
        assertFalse(p.consumeReconnect(true,true,false))
        assertTrue(p.consumeReconnect(true,true,true))
        assertFalse(p.consumeReconnect(true,true,true))
        p.onConnectivity(false)
        assertFalse(p.consumeReconnect(false,true,true))
    }
    @Test fun fallbackHasNoRemoteResources() {
        val json = JSONObject(ROUTE_ONLY_STYLE)
        assertEquals(8,json.getInt("version"))
        assertEquals(0,json.getJSONObject("sources").length())
        assertEquals("background",json.getJSONArray("layers").getJSONObject(0).getString("type"))
        assertFalse(ROUTE_ONLY_STYLE.contains("http"))
    }
}
