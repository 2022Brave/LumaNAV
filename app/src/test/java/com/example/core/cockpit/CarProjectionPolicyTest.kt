package com.example.core.cockpit
import com.example.data.model.VehicleTelemetry
import org.junit.Assert.*
import org.junit.Test
class CarProjectionPolicyTest {
    private val location = 30.0 to 78.0
    private val route = listOf(location, 30.01 to 78.0)
    private val t = VehicleTelemetry(isLiveGpsActive = true, gpsAccuracyMeters = 8f,
        reliableSpeed = true, speedKmh = 40, speedFixElapsedMillis = 1000L, hasLiveTravelBearing = true,
        headingDegrees = 12, nextTurnInstruction = "Turn left", nextTurnDistanceLabel = "250 m",
        etaTimeLabel = "14:25", remainingDistanceKm = 12f)
    @Test fun staleFixNeverBecomesLiveHostPosition() {
        val fresh = CarProjectionPolicy.snapshot(true,false,"Valhalla",location,1000L,2000L,t,route)
        assertEquals(location, fresh.position)
        assertEquals("250 m", fresh.turnDistance)
        val stale = CarProjectionPolicy.snapshot(true,false,"Valhalla",location,1000L,12000L,t,route)
        assertNull(stale.position)
        assertNull(stale.speedKmh)
        assertNull(stale.instruction)
    }
    @Test fun nativeProgressDoesNotAlterHostGuidanceGeometry() {
        val fresh = CarProjectionPolicy.snapshot(true,false,"Valhalla",location,1000L,2000L,t,route,.5)
        assertEquals(route, fresh.route)
        assertEquals(.5, fresh.routeProgressFraction, 0.0)
        val stale = CarProjectionPolicy.snapshot(true,false,"Valhalla",location,1000L,12000L,t,route,.5)
        assertEquals(.5, stale.routeProgressFraction, 0.0)
        assertNull(stale.position)
        val arrived = CarProjectionPolicy.snapshot(true,false,"Valhalla",location,1000L,2000L,t,route,1.0)
        assertEquals(1.0, arrived.routeProgressFraction, 0.0)
        val external = CarProjectionPolicy.snapshot(true,true,"Google Maps Sync",location,1000L,2000L,t,route,.5)
        assertTrue(external.route.isEmpty())
        assertEquals(0.0, external.routeProgressFraction, 0.0)
    }
    @Test fun externalRouteGeometryIsNeverExported() {
        val external = CarProjectionPolicy.snapshot(true,true,"Google Maps Sync",location,1000L,2000L,t,route)
        assertTrue(external.route.isEmpty())
        assertEquals("Turn left", external.instruction)
        val lost = CarProjectionPolicy.snapshot(true,true,"External sync interrupted",location,1000L,2000L,t,route)
        assertNull(lost.instruction)
        assertNull(lost.eta)
    }

    @Test fun parkedArrowRetainsActualCourseAcrossHostRecreationWithoutClaimingLiveBearing() {
        val stopped = t.copy(hasLiveTravelBearing = false, lastTravelBearingDegrees = 122, speedKmh = 0)
        val fresh = CarProjectionPolicy.snapshot(true, false, "Valhalla", location, 1000L, 2000L, stopped, route)
        assertNull(fresh.bearing)
        assertEquals(122, fresh.retainedBearing)
        assertEquals(location, fresh.position)
        val stale = CarProjectionPolicy.snapshot(true, false, "Valhalla", location, 1000L, 12000L, stopped, route)
        assertNull(stale.retainedBearing)
        assertNull(stale.position)
    }

    @Test fun routeMatchingWithoutAcceptedGuidanceSuppressesPreviousEstimates() {
        val waiting = t.copy(nextTurnInstruction = "Matching current route position", remainingMinutes = 12)
        val snapshot = CarProjectionPolicy.snapshot(true, false, "Valhalla", location, 1000L, 2000L, waiting, route)
        assertEquals(location, snapshot.position)
        assertEquals(route, snapshot.route)
        assertNull(snapshot.instruction)
        assertNull(snapshot.eta)
        assertNull(snapshot.remainingKm)
        assertNull(snapshot.remainingMinutes)
    }

    @Test fun ambiguousPositionKeepsRawGpsAndRouteButWithholdsGuidance() {
        val uncertain = t.copy(nextTurnInstruction = com.example.data.maps.RoutePositionStatus.UNCERTAIN,
            remainingMinutes = 12)
        val snapshot = CarProjectionPolicy.snapshot(true, false, "Valhalla", location, 1000L, 2000L, uncertain, route, .25)
        assertEquals(location, snapshot.position)
        assertEquals(route, snapshot.route)
        assertEquals(.25, snapshot.routeProgressFraction, 0.0)
        assertNull(snapshot.instruction)
        assertNull(snapshot.eta)
        assertNull(snapshot.remainingKm)
        assertNull(snapshot.remainingMinutes)
    }

}
