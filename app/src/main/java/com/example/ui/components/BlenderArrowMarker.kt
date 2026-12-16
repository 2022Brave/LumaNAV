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
internal object BlenderArrowMarker {
    private data class V(val x: Float, val y: Float, val z: Float)
    private data class Triangle(val a: V, val b: V, val c: V, val color: Int) {
        val depth = (a.z+b.z+c.z) / 3f
    }

    @Volatile private var cached: Bitmap? = null
    @Volatile private var unavailable = false
    @Synchronized fun load(context: Context): Bitmap? {
        cached?.takeUnless { it.isRecycled }?.let { return it }
        if (unavailable) return null
        val bitmap = runCatching {
            val raw = context.assets.open("luma_arrow.json").use {
                require(it.available() in 1..400_000)
                it.bufferedReader().readText()
            }
            val obj = JSONObject(raw)
            require(obj.getInt("version") == 1 && obj.getString("kind") == "navigation-arrow")
            val source = obj.getJSONArray("triangles")
            require(source.length() in 1..64)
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
            val width=64; val height=72
            val hi = Bitmap.createBitmap(width*3,height*3,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(hi).apply { scale(3f,3f) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val path=Path()
            fun px(v: V)=32f+v.x*23f
            fun py(v: V)=39f-v.y*19f
            // Thin dark separation rim, not a large glow or a car silhouette.
            val outline = Path().apply {
                moveTo(32f,7.65f); lineTo(8.54f,58.38f)
                lineTo(32f,48.88f); lineTo(55.46f,58.38f); close()
            }
            paint.color=Color.rgb(5,22,29)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=3.5f
            paint.strokeJoin=Paint.Join.ROUND
            canvas.drawPath(outline,paint)
            paint.style=Paint.Style.FILL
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
