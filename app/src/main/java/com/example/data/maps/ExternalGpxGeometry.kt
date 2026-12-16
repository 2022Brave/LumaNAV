package com.example.data.maps

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Explicitly imported reference geometry only: never turn guidance, a matched
 * road, or a claim about the current route of another navigation application. */
internal object ExternalGpxGeometry {
    private const val MAX_BYTES = 2_000_000
    private const val MAX_POINTS = 20_000
    private const val MAX_SEGMENTS = 256

    fun parse(input: InputStream): List<List<Pair<Double, Double>>> {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(n > 0 && bytes.size() + n <= MAX_BYTES) { "GPX exceeds size limit" }
            bytes.write(buffer, 0, n)
        }
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            setInput(ByteArrayInputStream(bytes.toByteArray()), null)
        }
        val segments = mutableListOf<List<Pair<Double, Double>>>()
        var current: MutableList<Pair<Double, Double>>? = null
        var segmentDepth = -1
        var pointTag = ""
        var count = 0
        var rootSeen = false
        val path = mutableListOf<String>()
        while (true) {
            when (parser.nextToken()) {
                XmlPullParser.DOCDECL -> error("GPX document types are not supported")
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.START_TAG -> {
                    require(parser.depth <= 32)
                    path.add(parser.name)
                    if (parser.depth == 1) {
                        require(!rootSeen && parser.name == "gpx") { "Not a GPX document" }
                        rootSeen = true
                    }
                    if (path == listOf("gpx", "trk", "trkseg") || path == listOf("gpx", "rte")) {
                        require(current == null && segments.size < MAX_SEGMENTS)
                        current = mutableListOf()
                        segmentDepth = parser.depth
                        pointTag = if (parser.name == "trkseg") "trkpt" else "rtept"
                    } else if (current != null && parser.depth == segmentDepth + 1 && parser.name == pointTag) {
                        val lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                        val lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                        require(lat != null && lon != null && lat.isFinite() && lon.isFinite() &&
                            lat in -90.0..90.0 && lon in -180.0..180.0) { "Invalid GPX coordinate" }
                        require(++count <= MAX_POINTS) { "Too many GPX points" }
                        current.add(lat to lon)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (current != null && parser.depth == segmentDepth) {
                        if (current.size >= 2) segments.add(current.toList())
                        current = null
                        segmentDepth = -1
                    }
                    if (path.isNotEmpty()) path.removeAt(path.lastIndex)
                }
            }
        }
        require(rootSeen && segments.isNotEmpty()) { "No usable GPX track or route" }
        return segments.toList()
    }
}
