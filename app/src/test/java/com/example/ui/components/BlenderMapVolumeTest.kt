package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test

class BlenderMapVolumeTest {
    private val shape=BlenderMapVolume.Shape(listOf(-1.0 to -2.0,1.0 to -2.0,1.0 to 2.0,-1.0 to 2.0),"#AABBCC",0.1,1.5)
    @Test fun closedGeographicVolumeWithPositiveHeight() {
        val p=BlenderMapVolume.parts(listOf(shape),28.0,77.0,90,16.0).single()
        assertEquals(p.ring.first(),p.ring.last())
        assertTrue(p.height>p.base)
        assertTrue(p.ring[2].second>p.ring[1].second)
    }
    @Test fun invalidAndHighwayZoomUseFallback() {
        assertTrue(BlenderMapVolume.parts(listOf(shape),28.0,77.0,0,14.8).isEmpty())
        assertTrue(BlenderMapVolume.parts(listOf(shape),28.0,179.999,0,16.0).isEmpty())
    }
}
