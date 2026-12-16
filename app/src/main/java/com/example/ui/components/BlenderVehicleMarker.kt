package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.sqrt
import kotlin.math.roundToInt

/**
 * Real Blender-exported mesh, projected once into a screen-space map symbol.
 * Not a world-depth-integrated 3D layer: the map still owns location and rotation.
 * No additional GL context, model animation loop or per-GPS-tick mesh rendering.
 */
internal object BlenderVehicleMarker {
    private data class V(val x: Float, val y: Float, val z: Float)
    private data class Triangle(val a: V, val b: V, val c: V, val color: Int) {
        val depth = (-.55f * (a.y+b.y+c.y) + .835f * (a.z+b.z+c.z)) / 3f
    }

    @Volatile private var cached: Bitmap? = null
    @Volatile private var unavailable = false
    @Synchronized fun load(context: Context): Bitmap? {
        cached?.takeUnless { it.isRecycled }?.let { return it }
        if (unavailable) return null
        val bitmap = runCatching {
            val raw = context.assets.open("luma_vehicle.json").use {
                require(it.available() in 1..400_000)
                it.bufferedReader().readText()
            }
            val obj = JSONObject(raw)
            require(obj.getInt("version") == 1)
            val source = obj.getJSONArray("triangles")
            require(source.length() in 1..1200)
            fun vertex(a: JSONArray): V {
                require(a.length() == 3)
                val x = a.getDouble(0).toFloat()
                val y = a.getDouble(1).toFloat()
                val z = a.getDouble(2).toFloat()
                require(x.isFinite() && y.isFinite() && z.isFinite() &&
                    x in -10f..10f && y in -10f..10f && z in -10f..10f)
                return V(x,y,z)
            }
            val triangles = (0 until source.length()).map { index ->
                val row = source.getJSONArray(index)
                val points = row.getJSONArray(0)
                val material = row.getJSONArray(1)
                require(points.length() == 3 && material.length() == 3)
                val a = vertex(points.getJSONArray(0))
                val b = vertex(points.getJSONArray(1))
                val c = vertex(points.getJSONArray(2))
                val ux = b.x-a.x; val uy = b.y-a.y; val uz = b.z-a.z
                val vx = c.x-a.x; val vy = c.y-a.y; val vz = c.z-a.z
                val nx = uy*vz-uz*vy; val ny = uz*vx-ux*vz; val nz = ux*vy-uy*vx
                val len = sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(.00001f)
                val light = (.54f + .46f * ((-.35f*nx-.35f*ny+.87f*nz)/len).coerceIn(0f,1f))
                fun component(i: Int): Int {
                    val v = material.getDouble(i).toFloat()
                    require(v.isFinite() && v in 0f..1f)
                    return (sqrt(v)*light*255f).roundToInt().coerceIn(0,255)
                }
                Triangle(a,b,c,Color.rgb(component(0),component(1),component(2)))
            }.sortedBy { it.depth }
            val width=88; val height=104
            val hi = Bitmap.createBitmap(width*2,height*2,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(hi).apply { scale(2f,2f) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawOval(18f,17f,70f,94f,paint.apply { color=Color.argb(85,0,0,0) })
            canvas.drawOval(18f,13f,70f,90f,paint.apply { color=Color.argb(68,0,217,245) })
            val path=Path()
            fun px(v: V)=44f+v.x*25f
            fun py(v: V)=57f-v.y*18f-v.z*12f
            for (triangle in triangles) {
                path.reset()
                path.moveTo(px(triangle.a),py(triangle.a))
                path.lineTo(px(triangle.b),py(triangle.b))
                path.lineTo(px(triangle.c),py(triangle.c))
                path.close()
                paint.color=triangle.color
                canvas.drawPath(path,paint)
            }
            Bitmap.createScaledBitmap(hi,width,height,true).apply {
                density=android.util.DisplayMetrics.DENSITY_DEFAULT
                hi.recycle()
            }
        }.getOrNull()
        if (bitmap == null) unavailable = true else cached = bitmap
        return bitmap
    }
}
