package com.example.core.cockpit
import org.junit.Assert.*
import org.junit.Test

class RouteRibbonGeometryTest {
    private val route = listOf(30.0 to 78.0, 30.005 to 78.0, 30.01 to 78.0, 30.015 to 78.005)
    @Test fun noRibbonWithoutLiveMatchingLocation() {
        val p = RouteRibbonGeometry.prepare(route)
        assertNull(RouteRibbonGeometry.excerpt(p, route.first(), 0f, false, 5f, 0))
        assertNull(RouteRibbonGeometry.excerpt(p, route.first(), 0f, true, 70f, 0))
        assertNull(RouteRibbonGeometry.excerpt(p, route.last(), 0f, true, 5f, 0))
        assertNull(RouteRibbonGeometry.excerpt(p, route.first(), Float.NaN, true, 5f, 0))
        assertNull(RouteRibbonGeometry.prepare(listOf(30.0 to 78.0, Double.NaN to 78.0)))
    }
    @Test fun validRouteUsesActualGeometryAndBearingOnlyWhenAvailable() {
        val p = RouteRibbonGeometry.prepare(route)
        val north = RouteRibbonGeometry.excerpt(p, route.first(), 0f, true, 5f, null)!!
        assertFalse(north.headingUp)
        assertEquals(0.0, north.points.first().x, 0.01)
        assertTrue(north.points.last().y in 890.0..910.0)
        val east = RouteRibbonGeometry.excerpt(p, route.first(), 0f, true, 5f, 90)!!
        assertTrue(east.headingUp)
        assertTrue(east.points.last().x < -890)
    }
    @Test fun adaptivePreviewKeepsRealGeometryAndClampsHorizon() {
        val p = RouteRibbonGeometry.prepare(route)!!
        val near = RouteRibbonGeometry.excerpt(p, route.first(), 0f, true, 5f, null, 200.0)!!
        assertTrue(near.points.last().y in 199.0..201.0)
        val far = RouteRibbonGeometry.excerpt(p, route.first(), 0f, true, 5f, null, 5000.0)!!
        assertTrue(far.points.last().y > 1600.0)
    }
    @Test fun sharedProgressStartsAtCurrentRouteSegmentNotOriginalStart() {
        val p = RouteRibbonGeometry.prepare(route)!!
        val fraction = (p.meters[1] / p.meters.last()).toFloat()
        val r = RouteRibbonGeometry.excerpt(p, route[1], fraction, true, 5f, null)!!
        assertEquals(0.0, r.points.first().y, 0.1)
        assertTrue(r.points.last().y > 0.0)
    }
}
