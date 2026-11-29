package com.example.data.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExternalMapsIntentTest {

    @Test
    fun parsesGeoPlaceQueryWithEncodedSpacesAndPunctuation() {
        val target = DestinationSearchRepository.parseExternalMapsIntent(
            "geo:0,0?q=Sector%2050%2C%20Noida",
            null
        )

        assertNotNull(target)
        assertEquals("Sector 50, Noida", target!!.queryLabel)
        assertNull(target.latitude)
        assertNull(target.longitude)
    }

    @Test
    fun parsesGeoCoordinates() {
        val target = DestinationSearchRepository.parseExternalMapsIntent(
            "geo:28.6139,77.2090",
            null
        )

        assertNotNull(target)
        assertEquals(28.6139, target!!.latitude!!, 0.000001)
        assertEquals(77.2090, target.longitude!!, 0.000001)
    }

    @Test
    fun preservesLiteralPlusCharactersInEncodedPlaceQuery() {
        val target = DestinationSearchRepository.parseExternalMapsIntent(
            "geo:0,0?q=C%2B%2B+Cafe",
            null
        )

        assertNotNull(target)
        assertEquals("C++ Cafe", target!!.queryLabel)
    }
}
