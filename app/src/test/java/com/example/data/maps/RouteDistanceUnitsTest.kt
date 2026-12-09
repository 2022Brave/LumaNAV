package com.example.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RouteDistanceUnitsTest {
    private val repository = DestinationSearchRepository(ApplicationProvider.getApplicationContext<Context>())

    @Test fun osrmLongRouteConvertsMetresExactlyOnce() {
        val json = JSONObject("""{"routes":[{"distance":1200000,"duration":60000,"geometry":{"coordinates":[[77.2,28.6],[78.1,29.9]]}}]}""")
        val route = repository.parseOsrmRoute(json, "Destination")
        assertNotNull(route)
        assertEquals(1200f, route!!.distanceKm, 0.001f)
    }

    @Test fun valhallaLongRouteAlreadyUsesKilometres() {
        val json = JSONObject("""{"trip":{"summary":{"length":1200,"time":60000},"legs":[{"shape":"??AA"}]}}""")
        val route = repository.parseValhallaRoute(json, "Destination")
        assertNotNull(route)
        assertEquals(1200f, route!!.distanceKm, 0.001f)
    }
}
