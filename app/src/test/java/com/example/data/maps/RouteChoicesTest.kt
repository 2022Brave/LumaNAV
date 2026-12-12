package com.example.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RouteChoicesTest {
    private val repo = DestinationSearchRepository(ApplicationProvider.getApplicationContext<Context>())
    @Test fun osrmAlternativesRetainOwnGeometryAndDistance() {
        val json = JSONObject("""{"routes":[{"distance":10000,"duration":600,"geometry":{"coordinates":[[77,28],[77.1,28]]}},{"distance":12000,"duration":720,"geometry":{"coordinates":[[77,28],[77.05,28.05],[77.1,28]]}},{"distance":10000,"duration":600,"geometry":{"coordinates":[[77,28],[77.1,28]]}}]}""")
        val routes = repo.parseOsrmRoutes(json,"Town")
        assertEquals(2,routes.size)
        assertEquals(12f,routes[1].distanceKm,0.01f)
        assertEquals(3,routes[1].polylinePoints.size)
        assertEquals(12,routes[1].durationMinutes)
    }
    @Test fun valhallaAlternatesRetainOwnGeometry() {
        val json = JSONObject("""{"trip":{"summary":{"length":10,"time":600},"legs":[{"shape":"??AA"}]},"alternates":[{"trip":{"summary":{"length":12,"time":720},"legs":[{"shape":"??CC"}]}}]}""")
        val routes = repo.parseValhallaRoutes(json,"Town")
        assertEquals(2,routes.size)
        assertEquals(12f,routes[1].distanceKm,0.01f)
        assertNotEquals(routes[0].polylinePoints,routes[1].polylinePoints)
    }
    @Test fun routeOfferExpiresAndRejectsMovedOriginOrChangedPreferences() {
        val origin = 28.0 to 77.0
        val preferences = RoutingPreferences()
        val offer = RouteChoiceOffer(origin,1000L,preferences,emptyMap())
        assertTrue(offer.canSelect(origin,2000L,preferences))
        assertTrue(offer.canSelect(28.0004 to 77.0,2000L,preferences))
        assertFalse(offer.canSelect(28.0005 to 77.0,2000L,preferences))
        assertFalse(offer.canSelect(Double.NaN to 77.0,2000L,preferences))
        assertFalse(offer.canSelect(origin,122000L,preferences))
        assertFalse(offer.canSelect(28.01 to 77.0,2000L,preferences))
        assertFalse(offer.canSelect(origin,2000L,RoutingPreferences(avoidTolls=true)))
    }
    @Test fun exactDistanceSupportsArrivalThresholdWithoutDisplayRounding() {
        val distance = DestinationSearchRepository.distanceMeters(28.0,77.0,28.0002,77.0)
        assertEquals(0.0, DestinationSearchRepository.distanceMeters(28.0,77.0,28.0,77.0),0.0001)
        assertTrue(distance in 20.0..25.0)
        assertTrue(DestinationSearchRepository.distanceMeters(28.0,77.0,28.0004,77.0) > 35.0)
        assertTrue(DestinationSearchRepository.distanceMeters(91.0,77.0,28.0,77.0).isInfinite())
        assertEquals(0.1f,DestinationSearchRepository.haversineKm(28.0,77.0,28.0,77.0),0.0001f)
    }

    @Test fun corridorRejectsBehindAndDistantResults() {
        val route = RouteMatcher.prepare(listOf(28.0 to 77.0,28.0 to 77.01,28.0 to 77.2))!!
        assertNotNull(StopCorridor.rank(route,0.2,28.001,77.06))
        assertNull(StopCorridor.rank(route,0.2,28.0,77.01))
        assertNull(StopCorridor.rank(route,0.2,28.05,77.06))
        assertEquals(77.1,route.pointAtFraction(0.5).second,0.001)
    }
}
