package com.example.data.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteMatcherTest {

    @Test
    fun projectsLocationOntoRouteAndCalculatesRemainingDistance() {
        val route = listOf(
            28.0000 to 77.0000,
            28.0000 to 77.0100,
            28.0000 to 77.0200
        )
        val match = RouteMatcher.matchLocationToRoute(28.0002, 77.0100, route)
        assertNotNull(match)
        assertTrue(match!!.distanceToRouteMeters < 30.0)
        assertTrue(match.remainingDistanceMeters in 900.0..1_300.0)
        assertEquals(0.5, match.progressFraction, 0.08)
    }

    @Test
    fun locationFarFromRouteRetainsCrossTrackDistance() {
        val route = listOf(28.0000 to 77.0000, 28.0000 to 77.0100)
        val match = RouteMatcher.matchLocationToRoute(28.01, 77.005, route)
        assertNotNull(match)
        assertTrue(match!!.distanceToRouteMeters > 900.0)
    }

    @Test fun overlappingSegmentsPreferPlausibleProgress() {
        val route = RouteMatcher.prepare(listOf(28.0 to 77.0, 28.0 to 77.01, 28.01 to 77.01,
            28.0 to 77.01, 28.0 to 77.0))!!
        val first = route.match(28.0, 77.005, .1, 0.0..0.3)!!
        val last = route.match(28.0, 77.005, .9, .7..1.0)!!
        assertTrue(first.progressFraction < .3)
        assertTrue(last.progressFraction > .7)
        assertTrue(last.distanceToRouteMeters < 1.0)
    }
    @Test fun oppositeLocalHeadingDoesNotOverrideNearbyAlignedSegment() {
        val route = RouteMatcher.prepare(listOf(28.0 to 77.0, 28.0 to 77.01,
            28.01 to 77.01, 28.0 to 77.01, 28.0 to 77.0))!!
        val match = route.match(28.0, 77.005, .1, 0.0..0.3, 270)!!
        assertTrue(match.progressFraction > .7)
        assertTrue(match.headingErrorDegrees!! < 10.0)
    }

    @Test fun denseStraightVerticesRetainContraryHeadingEvidence() {
        // Each segment is only ~6.7 m. There is no bend near the fix.
        val route = RouteMatcher.prepare((0..20).map { 0.0 to it * .00006 })!!
        val match = route.match(0.0, .00063, travelBearing = 270)!!
        assertTrue(match.distanceFromSegmentEndMeters!! < 18.0)
        assertEquals(18.0, match.straightCorridorClearanceMeters!!, .001)
        assertTrue(RouteDirectionEvidence.contradicts(match, 5f, 40, 100.0))
    }

    @Test fun denseGeometryAtABendCannotSupplyStraightCorridorEvidence() {
        val route = RouteMatcher.prepare((0..10).map { 0.0 to it * .00006 } +
            (1..10).map { it * .00006 to .0006 })!!
        val match = route.match(0.0, .00057, travelBearing = 270)!!
        assertNull(match.straightCorridorClearanceMeters)
        assertTrue(!RouteDirectionEvidence.contradicts(match, 5f, 40, 100.0))
    }

    @Test fun antimeridianAndDuplicateGeometry() {
        val route = listOf(10.0 to 179.99, 10.0 to -179.99)
        val match = RouteMatcher.matchLocationToRoute(10.0, 180.0, route)!!
        assertEquals(.5, match.progressFraction, .001)
        assertTrue(match.distanceToRouteMeters < 1.0)
        assertNull(RouteMatcher.prepare(listOf(10.0 to 1.0, 10.0 to 1.0)))
    }

    @Test
    fun invalidOrInsufficientRouteReturnsNull() {
        assertNull(RouteMatcher.matchLocationToRoute(28.0, 77.0, emptyList()))
        assertNull(RouteMatcher.matchLocationToRoute(28.0, 77.0, listOf(28.0 to 77.0)))
        assertNull(RouteMatcher.matchLocationToRoute(91.0, 77.0, listOf(28.0 to 77.0, 28.1 to 77.1)))
    }

    @Test fun nearbyReachableOpposingLegsRequireCourseOrContinuity() {
        val route = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to .0009,
            .00006 to .0009, .00006 to 0.0))!!
        val uncertain = route.match(.00003, .00045, .25, 0.0..1.0, horizontalAccuracyMeters = 8f)!!
        assertTrue(uncertain.ambiguousProgress)
        val aligned = route.match(.00003, .00045, .25, 0.0..1.0, travelBearing = 90, horizontalAccuracyMeters = 8f)!!
        assertTrue(!aligned.ambiguousProgress)
        assertEquals(0, aligned.segmentIndex)
        val reachable = route.match(.00003, .00045, .25, 0.0..0.4, horizontalAccuracyMeters = 8f)!!
        assertTrue(!reachable.ambiguousProgress)
        assertEquals(0, reachable.segmentIndex)
    }

    @Test fun sameDirectionParallelLoopCannotBeResolvedByCourseAlone() {
        val route = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to .0009,
            .00003 to .0009, .00003 to 0.0, .00006 to 0.0, .00006 to .0009))!!
        val match = route.match(.00003, .00045, .15, 0.0..1.0,
            travelBearing = 90, horizontalAccuracyMeters = 8f)!!
        assertTrue(match.ambiguousProgress)
        assertTrue(match.distanceToRouteMeters < 5.0)
    }

    @Test fun denseStraightVerticesDoNotLookLikeSeparateRoads() {
        val route = RouteMatcher.prepare((0..60).map { 0.0 to it * .00004 })!!
        val match = route.match(0.0, .0012, .5, 0.0..1.0,
            horizontalAccuracyMeters = 20f)!!
        assertTrue(!match.ambiguousProgress)
    }

    @Test fun shortFoldedJunctionCanBeAmbiguousBeforeSixtyMetresOfSeparation() {
        val route = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to .00038,
            .00004 to .00038, .00004 to 0.0))!!
        val uncertain = route.match(.00002, .00020, .25, 0.0..1.0,
            horizontalAccuracyMeters = 8f)!!
        assertTrue(uncertain.ambiguousProgress)
        val aligned = route.match(.00002, .00020, .25, 0.0..1.0,
            travelBearing = 90, horizontalAccuracyMeters = 8f)!!
        assertTrue(!aligned.ambiguousProgress)
        assertEquals(0, aligned.segmentIndex)
    }

    @Test fun weakButTrustedAccuracyRetainsCompetingLegWithinReportedRadius() {
        // The second reachable leg is ~29 m from the observation. A 32 m
        // accuracy fix alone cannot discriminate the two parallel routes.
        val route = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to .0009,
            .00026 to .0009, .00026 to 0.0))!!
        val uncertain = route.match(0.0, .00045, .25, 0.0..1.0,
            horizontalAccuracyMeters = 32f)!!
        assertTrue(uncertain.ambiguousProgress)
        val precise = route.match(0.0, .00045, .25, 0.0..1.0,
            horizontalAccuracyMeters = 5f)!!
        assertTrue(!precise.ambiguousProgress)
    }

    @Test fun broadAccuracyDoesNotMisclassifyDenseStraightRouteOrOrdinaryTurn() {
        val straight = RouteMatcher.prepare((0..60).map { 0.0 to it * .00004 })!!
        assertTrue(!straight.match(0.0, .0012, .5, 0.0..1.0,
            horizontalAccuracyMeters = 35f)!!.ambiguousProgress)
        val corner = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to .0005,
            .0005 to .0005))!!
        assertTrue(!corner.match(.00002, .00048, .5, 0.0..1.0,
            horizontalAccuracyMeters = 35f)!!.ambiguousProgress)
    }

}
