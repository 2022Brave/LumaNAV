package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class GlassBackdropAlignmentTest {
    @Test fun panelUsesGlobalCenterCropRatherThanOwnCrop() {
        val t=GlassBackdropAlignment(800f,400f,600f,100f).transform(400,400)!!
        assertEquals(2f,t.scale,0.001f)
        assertEquals(-600f,t.x,0.001f)
        assertEquals(-300f,t.y,0.001f)
    }
    @Test fun invalidGeometryFallsBack() {
        assertNull(GlassBackdropAlignment(0f,200f,0f,0f).transform(400,400))
        assertNull(GlassBackdropAlignment(400f,200f,Float.NaN,0f).transform(400,400))
    }
}
