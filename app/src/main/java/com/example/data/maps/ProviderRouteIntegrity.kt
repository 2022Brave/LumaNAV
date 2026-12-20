package com.example.data.maps

/** Untrusted provider responses must describe an entire route, not a usable-looking
 * prefix or geometry with gaps. Route endpoints are snapped to mapped roads, so
 * allow a bounded offset without claiming that the pin itself was reached. */
internal object ProviderRouteIntegrity {
    private const val MAX_ENDPOINT_OFFSET_METERS = 250.0

    /** Valhalla uses signed, delta-encoded polyline coordinates at precision 6.
     * Every coordinate pair must be complete and inside the geographic domain.
     * A valid prefix of malformed data is not an alternative route. */
    fun decodePolyline6(encoded: String): List<Pair<Double, Double>>? {
        var index = 0
        var latitude = 0L
        var longitude = 0L
        val points = ArrayList<Pair<Double, Double>>()
        fun readDelta(): Long? {
            var value = 0L
            // A valid longitude delta needs at most 30 bits after zigzag encoding.
            for (shift in 0..25 step 5) {
                if (index >= encoded.length) return null
                val byte = encoded[index++].code - 63
                if (byte !in 0..63) return null
                value = value or ((byte and 0x1f).toLong() shl shift)
                if (byte < 32) return if ((value and 1L) == 0L) value shr 1 else -(value shr 1) - 1L
            }
            return null
        }
        while (index < encoded.length) {
            latitude += readDelta() ?: return null
            longitude += readDelta() ?: return null
            if (latitude !in -90_000_000L..90_000_000L ||
                longitude !in -180_000_000L..180_000_000L) return null
            points.add(latitude / 1_000_000.0 to longitude / 1_000_000.0)
        }
        return points.takeIf { it.size >= 2 }
    }

    fun matchesRequest(points: List<Pair<Double, Double>>, origin: Pair<Double, Double>,
        destination: Pair<Double, Double>): Boolean {
        if (points.size < 2) return false
        val first = points.first()
        val last = points.last()
        val startOffset = DestinationSearchRepository.distanceMeters(first.first, first.second, origin.first, origin.second)
        val endOffset = DestinationSearchRepository.distanceMeters(last.first, last.second, destination.first, destination.second)
        return startOffset in 0.0..MAX_ENDPOINT_OFFSET_METERS && endOffset in 0.0..MAX_ENDPOINT_OFFSET_METERS
    }

    fun endpointNotice(points: List<Pair<Double, Double>>, pin: Pair<Double, Double>?): String? {
        val end = points.lastOrNull() ?: return null
        val target = pin ?: return null
        val offset = DestinationSearchRepository.distanceMeters(end.first, end.second, target.first, target.second)
        return if (offset.isFinite() && offset > 35.0)
            "Road route ends ${DestinationSearchRepository.formatDistanceMeters(offset)} from destination pin" else null
    }

    data class Completion(val label: String, val instruction: String, val message: String)

    // The tracker already requires sustained proximity to the road endpoint.
    // A separate distance to the actual selected pin prevents false arrival at
    // a snapped road access point. It does not promise a walking path.
    fun completion(pinDistanceMeters: Double?, pitStop: Boolean): Completion {
        val pinDistance = pinDistanceMeters?.takeIf { it.isFinite() && it >= 0.0 }
        val atPin = pinDistance != null && pinDistance <= 35.0
        if (atPin) return Completion("Arrived", "Destination reached",
            if (pitStop) "Pit stop reached · resume journey when ready" else "Destination reached")
        val detail = pinDistance?.let { " · destination pin ${DestinationSearchRepository.formatDistanceMeters(it)} away" }.orEmpty()
        return Completion("Route ended", "Driving route ended",
            "Driving route ended" + detail + if (pitStop) " · resume journey when ready" else "")
    }
}
