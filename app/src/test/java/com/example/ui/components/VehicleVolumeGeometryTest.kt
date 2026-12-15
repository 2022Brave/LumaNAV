package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class VehicleVolumeGeometryTest {
    @Test fun volumesAreClosedAndRotateWithCourse() {
        val north = VehicleVolumeGeometry.parts(30.0,78.0,0,16.0)
        val east = VehicleVolumeGeometry.parts(30.0,78.0,90,16.0)
        assertEquals(10,north.size)
        assertTrue(north.all { it.ring.first() == it.ring.last() && it.height > it.base })
        assertNotEquals(north,east)
        assertTrue(VehicleVolumeGeometry.parts(90.0,78.0,0,16.0).isEmpty())
    }
}
