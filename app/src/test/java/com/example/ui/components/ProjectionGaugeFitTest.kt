package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test
class ProjectionGaugeFitTest {
    @Test fun wideHudDoesNotSizeDigitsUsingOuterPanelWidth() {
        val narrow=ProjectionGaugeFit.maximumFont(200f,200f,true,false)
        val wide=ProjectionGaugeFit.maximumFont(600f,200f,true,false)
        assertEquals(narrow,wide,.001f)
        assertTrue(wide*2.05f < 200f-8.6f*6.4f)
        assertTrue(ProjectionGaugeFit.maximumFont(600f,200f,true,true)<=wide)
    }
}
