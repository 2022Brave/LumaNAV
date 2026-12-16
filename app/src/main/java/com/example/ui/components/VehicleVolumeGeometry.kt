package com.example.ui.components
import kotlin.math.*
/** Decorative world-space volumes. Zoom-adaptive symbol, not actual vehicle dimensions. */
internal object VehicleVolumeGeometry {
    data class Part(val ring: List<Pair<Double, Double>>, val color: String, val base: Double, val height: Double)
    fun parts(lat: Double, lon: Double, bearing: Int, zoom: Double): List<Part> {
        // Do not emit world-spanning polygons across the antimeridian. The
        // native bearing symbol remains the safe fallback near world boundaries.
        if (!lat.isFinite() || !lon.isFinite() || !zoom.isFinite() || abs(lat) >= 84.99 || abs(lon) >= 179.99) return emptyList()
        // One transform per vehicle update instead of repeating trigonometry
        // for every polygon vertex. Preserve the same closed native volumes.
        val latitudeCos = cos(Math.toRadians(lat))
        val scale = (1.30 * 2.0.pow(16.0 - zoom) * latitudeCos).coerceIn(0.35, 3.5)
        val angle = Math.toRadians(bearing.toDouble())
        val courseCos = cos(angle)
        val courseSin = sin(angle)
        val latitudeScale = scale / 111_320.0
        val longitudeScale = latitudeScale / latitudeCos
        fun point(x: Double, y: Double): Pair<Double, Double> {
            val north = (y * courseCos - x * courseSin) * latitudeScale
            val east = (x * courseCos + y * courseSin) * longitudeScale
            return (lat + north) to (((lon + east + 540.0) % 360.0) - 180.0)
        }
        fun box(w: Double, front: Double, back: Double, color: String, base: Double, top: Double): Part {
            val ring = listOf(point(-w, back), point(w, back), point(w, front), point(-w, front), point(-w, back))
            return Part(ring, color, base * scale, top * scale)
        }
        fun contour(coords: List<Pair<Double, Double>>, color: String, base: Double, top: Double): Part {
            val ring = coords.map { (x,y) -> point(x,y) }
            return Part(ring + ring.first(), color, base * scale, top * scale)
        }
        val body = listOf(-5.0 to -15.0, 5.0 to -15.0, 7.0 to -12.0, 7.0 to 11.0,
            5.2 to 15.0, -5.2 to 15.0, -7.0 to 11.0, -7.0 to -12.0)
        fun wheel(x: Double, y: Double) = contour(listOf(
            (x-1.5) to (y-3.0), (x+1.5) to (y-3.0),
            (x+1.5) to (y+3.0), (x-1.5) to (y+3.0)), "#182128", 0.0, 3.0)
        return listOf(box(8.2,17.0,-17.0,"#00D9F5",0.0,0.65),
            wheel(-6.8,9.0), wheel(6.8,9.0), wheel(-6.8,-9.0), wheel(6.8,-9.0),
            contour(body,"#A8BBC4",1.0,5.0),
            contour(listOf(-5.2 to -8.0,5.2 to -8.0,5.5 to 5.0,4.2 to 9.0,
                -4.2 to 9.0,-5.5 to 5.0),"#203943",5.0,8.6),
            contour(listOf(-4.0 to -6.0,4.0 to -6.0,4.5 to 2.8,3.4 to 5.0,
                -3.4 to 5.0,-4.5 to 2.8),"#DCE4E8",8.6,9.2),
            box(4.4,15.1,14.3,"#E3FCFF",3.6,4.4),
            box(4.5,-14.3,-15.1,"#EF545A",3.4,4.2),
            box(2.0,14.0,11.0,"#748C99",5.0,5.3))
    }
}
