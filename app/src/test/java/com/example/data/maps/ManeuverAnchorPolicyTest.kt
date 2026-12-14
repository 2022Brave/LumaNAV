package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test

class ManeuverAnchorPolicyTest {
    @Test fun providerShapeVertexControlsTurnDistance() {
        val route = RouteMatcher.prepare(listOf(0.0 to 0.0, 0.0 to 0.001, 0.0 to 0.004))!!
        assertEquals(250.0, ManeuverAnchorPolicy.distance(route, 1, 1000.0, 600.0), 0.01)
        assertEquals(1000.0, ManeuverAnchorPolicy.distance(route, 2, 1000.0, 600.0), 0.01)
        assertEquals(600.0, ManeuverAnchorPolicy.distance(route, -1, 1000.0, 600.0), 0.01)
    }
}
