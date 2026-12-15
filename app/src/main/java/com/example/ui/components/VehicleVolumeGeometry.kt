package com.example.ui.components
import kotlin.math.*
/** Decorative world-space volumes. Zoom-adaptive symbol, not actual vehicle dimensions. */
internal object VehicleVolumeGeometry {
    data class Part(val ring: List<Pair<Double, Double>>, val color: String, val base: Double, val height: Double)
    fun parts(lat: Double, lon: Double, bearing: Int, zoom: Double): List<Part> {
        if (!lat.isFinite() || !lon.isFinite() || !zoom.isFinite() || abs(lat) > 85 || abs(lon) > 180) return emptyList()
        val scale = (2.0.pow(16.0 - zoom) * cos(Math.toRadians(lat))).coerceIn(0.35, 3.5)
        val angle = Math.toRadians(bearing.toDouble())
        fun point(x: Double, y: Double): Pair<Double, Double> {
            val north = (y * cos(angle) - x * sin(angle)) * scale
            val east = (x * cos(angle) + y * sin(angle)) * scale
            return (lat + north / 111_320.0) to (((lon + east / (111_320.0 * cos(Math.toRadians(lat))) + 540.0) % 360.0) - 180.0)
        }
        fun box(w: Double, front: Double, back: Double, color: String, base: Double, top: Double): Part {
            val ring = listOf(point(-w, back), point(w, back), point(w, front), point(-w, front), point(-w, back))
            return Part(ring, color, base * scale, top * scale)
        }
        return listOf(box(8.0,17.0,-17.0,"#00D9F5",0.0,1.2),
            box(7.0,15.0,-15.0,"#B8C8CF",1.2,5.5), box(5.7,7.0,-8.0,"#263C46",5.5,9.0),
            box(4.8,4.0,-5.0,"#DCE4E8",9.0,9.8))
    }
}
