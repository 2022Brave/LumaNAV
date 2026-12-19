package com.example.data.maps

import org.junit.Assert.*
import org.junit.Test

class GuidanceTextTest {
    @Test fun removesDuplicatedLeadingDistances() {
        assertEquals("600 m · Turn right", GuidanceText.combined("600 m", "600 m · 600 m · Turn right"))
        assertEquals("Slight right", GuidanceText.combined("--", "Slight right"))
        assertEquals("2.5 km", GuidanceText.leadingDistance("In 2.5 km, turn left"))
    }

    @Test fun preservesRoadNamesAndLaterInstructions() {
        assertEquals("Continue to 100 Feet Road", GuidanceText.withoutLeadingDistance("Continue to 100 Feet Road"))
        assertEquals("Turn left, then in 200 m turn right", GuidanceText.withoutLeadingDistance("Turn left, then in 200 m turn right"))
        assertNull(GuidanceText.leadingDistance("ETA 17:24 · 43.2 km"))
    }

    @Test fun readsLongUnitsAndNonBreakingSpace() {
        assertEquals("250 m", GuidanceText.leadingDistance("250\u202fmetres · Turn left"))
        assertEquals("1.5 km", GuidanceText.leadingDistance("In 1.5 kilometers turn right"))
        assertEquals("Turn left", GuidanceText.withoutLeadingDistance("500\u00a0feet · Turn left"))
        assertEquals("Continue on 100 Feet Road", GuidanceText.withoutLeadingDistance("Continue on 100 Feet Road"))
    }
}
