package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class RoadDisplayPolicyTest {
    @Test fun primaryRoadsAreProminentAndAmbientIsRestrained() {
        val major = RoadDisplayPolicy.wireframe("highway_motorway_inner", false)!!
        val minor = RoadDisplayPolicy.wireframe("highway_minor", false)!!
        assertTrue(major.width > minor.width)
        assertTrue(major.width > RoadDisplayPolicy.wireframe("highway_motorway_inner", true)!!.width)
        assertNotEquals(major.color, minor.color)
        assertNotNull(RoadDisplayPolicy.wireframe("highway_major_subtle", false))
    }
    @Test fun nonRoadAndDuplicateLayersDoNotBecomeCyanRoads() {
        listOf("waterway", "boundary_country_z5-", "railway", "highway_major_casing",
            "highway_path", "road_pier", "lumanav-bearing-layer").forEach {
            assertNull(it, RoadDisplayPolicy.wireframe(it, false))
        }
    }
}
