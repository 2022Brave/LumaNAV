package com.example.data.maps
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
@RunWith(RobolectricTestRunner::class)
class ExternalGpxGeometryTest {
    private fun parse(xml: String) = ExternalGpxGeometry.parse(xml.byteInputStream())
    @Test fun segmentsRemainSeparate() {
        val segments = parse("""<gpx xmlns="http://www.topografix.com/GPX/1/1"><trk>
            <trkseg><trkpt lat="28" lon="77"/><trkpt lat="28.1" lon="77.1"/></trkseg>
            <trkseg><trkpt lat="29" lon="78"/><trkpt lat="29.1" lon="78.1"/></trkseg>
            </trk></gpx>""")
        assertEquals(2,segments.size)
        assertEquals(28.0 to 77.0,segments[0][0])
        assertEquals(29.0 to 78.0,segments[1][0])
    }
    @Test fun invalidAndWaypointOnlyRejected() {
        assertTrue(runCatching { parse("""<gpx><rte><rtept lat="91" lon="77"/></rte></gpx>""") }.isFailure)
        assertTrue(runCatching { parse("""<gpx><wpt lat="28" lon="77"/></gpx>""") }.isFailure)
        assertTrue(runCatching { parse("""<!DOCTYPE gpx><gpx><rte><rtept lat="28" lon="77"/><rtept lat="29" lon="78"/></rte></gpx>""") }.isFailure)
    }
}
