package com.example.widget
import org.junit.Assert.assertEquals
import org.junit.Test
class WidgetLayoutPolicyTest {
    @Test fun chooseBasedOnHostDimensions() {
        assertEquals(WidgetLayout.TRANSPORT,WidgetLayoutPolicy.choose(180,70))
        assertEquals(WidgetLayout.COMPACT,WidgetLayoutPolicy.choose(300,90))
        assertEquals(WidgetLayout.EXPANDED,WidgetLayoutPolicy.choose(300,140))
        assertEquals(WidgetLayout.COMPACT,WidgetLayoutPolicy.choose(0,0))
    }
}
