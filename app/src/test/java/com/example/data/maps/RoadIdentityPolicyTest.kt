package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test
class RoadIdentityPolicyTest {
    @Test fun explicitUpcomingHighwaysOnly() {
        assertEquals("NH 19", RoadIdentityPolicy.shield("Turn left onto NH-19"))
        assertEquals("SH 12A", RoadIdentityPolicy.shield("Continue on SH12A"))
        assertNull(RoadIdentityPolicy.shield("Destination NH 19 hotel"))
        assertNull(RoadIdentityPolicy.shield("Turn left onto Main Road"))
    }
}
