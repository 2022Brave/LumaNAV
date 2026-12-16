package com.example.ui.components

import android.content.Context
import org.json.JSONObject
import kotlin.math.*

/** Model-derived convex footprints with real native depth. Sloped surfaces are
 * approximated by extrusion, not a GLB triangle shader. A small symbolic scale
 * preserves visibility; this is not the physical size of the user's car. */
internal object BlenderMapVolume {
    internal data class Shape(val ring: List<Pair<Double,Double>>, val color: String, val base: Double, val height: Double)
    fun load(context: Context): List<Shape> = runCatching {
        val data = context.assets.open("luma_vehicle.json").use {
            require(it.available() in 1..400_000)
            it.bufferedReader().readText()
        }
        val json = JSONObject(data)
        require(json.getInt("version") == 1)
        val volumes = json.getJSONArray("volumes")
        require(volumes.length() in 1..24)
        (0 until volumes.length()).map { i ->
            val shape = volumes.getJSONObject(i)
            val ring = shape.getJSONArray("ring")
            require(ring.length() in 3..32)
            val points = (0 until ring.length()).map { j ->
                val vertex = ring.getJSONArray(j)
                val x = vertex.getDouble(0); val y = vertex.getDouble(1)
                require(x.isFinite() && y.isFinite() && abs(x) <= 4 && abs(y) <= 4)
                x to y
            }
            val color = shape.getString("color")
            val bottom = shape.getDouble("base"); val top = shape.getDouble("height")
            require(color.matches(Regex("#[0-9a-fA-F]{6}")) && bottom in 0.0..3.0 && top in 0.0..3.0 && top > bottom)
            Shape(points,color,bottom,top)
        }
    }.getOrDefault(emptyList())

    fun parts(shapes: List<Shape>, lat: Double, lon: Double, bearing: Int, zoom: Double): List<VehicleVolumeGeometry.Part> {
        if (shapes.isEmpty() || !lat.isFinite() || !lon.isFinite() || abs(lat) >= 84.9 || abs(lon) >= 179.99 ||
            !zoom.isFinite() || zoom !in 15.5..19.0 || bearing !in 0..359) return emptyList()
        val c = cos(Math.toRadians(lat))
        val scale = (17.0 * 2.0.pow(16.0-zoom) * c).coerceIn(2.0,30.0)
        val a = Math.toRadians(bearing.toDouble())
        val ca = cos(a); val sa = sin(a)
        return shapes.map { shape ->
            val ring = shape.ring.map { (x,y) ->
                (lat+(y*ca-x*sa)*scale/111320.0) to (lon+(x*ca+y*sa)*scale/(111320.0*c))
            }
            VehicleVolumeGeometry.Part(ring+ring.first(),shape.color,shape.base*scale,shape.height*scale)
        }
    }
}
