package com.example.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProviderRouteIntegrityTest {
    private val repo = DestinationSearchRepository(ApplicationProvider.getApplicationContext<Context>())
    private fun valhalla(summary: String, shape: String): JSONObject =
        JSONObject("""{"trip":{"summary":$summary,"legs":[{"shape":"$shape"}]}}""")
    private fun osrm(summary: String, coordinates: String): JSONObject =
        JSONObject("""{"routes":[{$summary,"geometry":{"coordinates":$coordinates}}]}""")

    @Test fun malformedPolylineCannotPublishItsValidPrefix() {
        assertEquals(listOf(0.0 to 0.0, .000001 to .000001), ProviderRouteIntegrity.decodePolyline6("??AA"))
        for (shape in listOf("??AA?", "??AA~", "??AA!", "??AA~~~~~~?", "??AA_?")) {
            assertNull(shape, ProviderRouteIntegrity.decodePolyline6(shape))
            assertNull(shape, repo.parseValhallaRoute(valhalla("""{"length":1,"time":60}""", shape), "Pin"))
        }
    }

    @Test fun validSixDigitCoordinatesAndNegativeDeltasArePreserved() {
        val points = ProviderRouteIntegrity.decodePolyline6("_krpu@_g|frCg^fE")!!
        assertEquals(28.6, points.first().first, .000001)
        assertEquals(77.2, points.first().second, .000001)
        assertEquals(28.6005, points.last().first, .000001)
        assertEquals(77.1999, points.last().second, .000001)
        assertNull(ProviderRouteIntegrity.decodePolyline6("_keqlD_suzqC_ibE?"))
    }

    @Test fun missingZeroOrInvalidTripMetricsCannotBecomeOneMinuteRoutes() {
        for (summary in listOf("""{"time":60}""", """{"length":0,"time":60}""",
            """{"length":1}""", """{"length":1,"time":0}""")) {
            assertNull(summary, repo.parseValhallaRoute(valhalla(summary, "??AA"), "Pin"))
        }
        for (summary in listOf(""""distance":0,"duration":60""", """"distance":100""",
            """"duration":60""", """"distance":100,"duration":0""")) {
            assertNull(summary, repo.parseOsrmRoute(osrm(summary, "[[77,28],[77.001,28]]"), "Pin"))
        }
    }

    @Test fun malformedOsrmVertexDoesNotBridgeMissingGeometry() {
        val summary = """"distance":100,"duration":60"""
        for (points in listOf("[[77,28],null,[77.001,28]]", "[[77,28],[],[77.001,28]]",
            "[[77,28],[77,99],[77.001,28]]")) {
            assertNull(points, repo.parseOsrmRoute(osrm(summary, points), "Pin"))
        }
        assertNotNull(repo.parseOsrmRoute(osrm(summary, "[[77,28],[77.001,28]]"), "Pin"))
    }

    @Test fun twoLocationRequestCannotAcceptDisconnectedOrReversedEndpoints() {
        val origin = 28.0 to 77.0
        val pin = 28.01 to 77.0
        assertTrue(ProviderRouteIntegrity.matchesRequest(listOf(28.0005 to 77.0, 28.009 to 77.0), origin, pin))
        assertFalse(ProviderRouteIntegrity.matchesRequest(listOf(origin, 28.005 to 77.0), origin, pin))
        assertFalse(ProviderRouteIntegrity.matchesRequest(listOf(pin, origin), origin, pin))
        assertFalse(ProviderRouteIntegrity.matchesRequest(listOf(origin, Double.NaN to 77.0), origin, pin))
    }

    @Test fun extraLegsCannotUseFirstLegGuidanceWithWholeTripSummary() {
        assertNull(repo.parseValhallaRoute(JSONObject("""{"trip":{"summary":{"length":2,"time":120},
            "legs":[{"shape":"??AA"},{"shape":"AACC"}]}}"""), "Pin"))
        assertNull(repo.parseOsrmRoute(JSONObject("""{"routes":[{"distance":100,"duration":60,
            "geometry":{"coordinates":[[77,28],[77.001,28]]},"legs":[{},{}]}]}"""), "Pin"))
    }

    @Test fun snappedEndpointIsDisclosedBeforeArrival() {
        val origin = 28.0 to 77.0
        val end = 28.01 to 77.0
        assertNull(ProviderRouteIntegrity.endpointNotice(listOf(origin, end), end))
        val notice = ProviderRouteIntegrity.endpointNotice(listOf(origin, end), 28.011 to 77.0)
        assertEquals("Road route ends 111 m from destination pin", notice)
    }

    @Test fun roadAccessPointCompletionDoesNotClaimArrivalAtDistantPin() {
        assertEquals("Arrived", ProviderRouteIntegrity.completion(30.0, false).label)
        val access = ProviderRouteIntegrity.completion(80.0, false)
        assertEquals("Route ended", access.label)
        assertEquals("Driving route ended · destination pin 80 m away", access.message)
        assertEquals("Driving route ended", ProviderRouteIntegrity.completion(null, false).instruction)
        val pitStop = ProviderRouteIntegrity.completion(80.0, true)
        assertTrue(pitStop.message.endsWith("resume journey when ready"))
        assertFalse(pitStop.message.contains("Pit stop reached"))
    }
}
