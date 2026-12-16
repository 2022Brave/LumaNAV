package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class VehicleVolumeGeometryTest {
    @Test fun volumesAreClosedAndRotateWithCourse() {
        val north = VehicleVolumeGeometry.parts(30.0,78.0,0,16.0)
        val east = VehicleVolumeGeometry.parts(30.0,78.0,90,16.0)
        assertEquals(11,north.size)
        assertTrue(north.all { it.ring.first() == it.ring.last() && it.height > it.base })
        assertNotEquals(north,east)
        assertTrue(VehicleVolumeGeometry.parts(90.0,78.0,0,16.0).isEmpty())
    }
    @Test fun invalidOrWorldBoundaryCoordinatesUseFallback() {
        assertTrue(VehicleVolumeGeometry.parts(0.0, 179.999, 90, 16.0).isEmpty())
        assertTrue(VehicleVolumeGeometry.parts(0.0, -179.999, 90, 16.0).isEmpty())
        assertTrue(VehicleVolumeGeometry.parts(84.999, 0.0, 0, 16.0).isEmpty())
        assertTrue(VehicleVolumeGeometry.parts(Double.NaN, 78.0, 0, 16.0).isEmpty())
        assertTrue(VehicleVolumeGeometry.parts(30.0, 78.0, 0, Double.NaN).isEmpty())
    }

    @Test fun cardinalHeadingTransformsFrontLampInExpectedDirection() {
        val lat = 30.0
        val lon = 78.0
        val north = VehicleVolumeGeometry.parts(lat, lon, 0, 16.0)[8].ring
        val east = VehicleVolumeGeometry.parts(lat, lon, 90, 16.0)[8].ring
        assertTrue(north.all { it.first > lat })
        assertTrue(east.all { it.second > lon })
        assertEquals(north.first(), north.last())
        assertEquals(east.first(), east.last())
    }

    @Test fun geometryRemainsFiniteAcrossZoomAndHeading() {
        for (zoom in listOf(12.0, 16.0, 20.0)) {
            for (bearing in listOf(0, 90, 180, 270, 359)) {
                val parts = VehicleVolumeGeometry.parts(29.95, 78.16, bearing, zoom)
                assertEquals(11, parts.size)
                assertTrue(parts.all { part ->
                    part.height.isFinite() && part.base.isFinite() && part.height > part.base &&
                        part.ring.first() == part.ring.last() &&
                        part.ring.all { (lat, lon) -> lat in -85.0..85.0 && lon in -180.0..180.0 }
                })
            }
        }
    }
}
