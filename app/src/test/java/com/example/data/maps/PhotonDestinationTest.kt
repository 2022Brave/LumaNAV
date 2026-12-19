package com.example.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.IOException
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PhotonDestinationTest {
    private val repo = DestinationSearchRepository(ApplicationProvider.getApplicationContext<Context>())

    @Test fun validEmptyResponseIsNotAProviderError() {
        assertTrue(repo.parsePhotonCandidates(JSONObject("""{"features":[]}"""), "Delhi").isEmpty())
    }

    @Test(expected = IOException::class)
    fun malformedResponseIsNotReportedAsNoPlaces() {
        repo.parsePhotonCandidates(JSONObject("""{"error":"temporarily unavailable"}"""), "Delhi")
    }

    @Test(expected = IOException::class)
    fun allInvalidCoordinatesFailClosed() {
        repo.parsePhotonCandidates(JSONObject("""{"features":[{"geometry":{"coordinates":[77,99]}}]}"""), "Delhi")
    }

    @Test fun validCoordinatesSurviveMalformedAndDuplicateFeatures() {
        val json = JSONObject("""{"features":[
            {"geometry":{"coordinates":[77.2,28.6]},"properties":{"name":"Delhi","osm_id":12,"osm_type":"N"}},
            {"geometry":{"coordinates":[77.2,28.6]},"properties":{"name":"Delhi","osm_id":12,"osm_type":"N"}},
            {"geometry":{"coordinates":[181,28]}}
            ]}""")
        val candidates = repo.parsePhotonCandidates(json, "Delhi")
        assertEquals(1, candidates.size)
        assertEquals(28.6, candidates.single().latitude!!, .0001)
        assertEquals(77.2, candidates.single().longitude!!, .0001)
        assertFalse(candidates.single().isDemo)
    }
}
