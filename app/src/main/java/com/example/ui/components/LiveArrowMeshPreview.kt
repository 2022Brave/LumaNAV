package com.example.ui.components

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sqrt

/** Isolated interactive GLES mesh inspection. No second renderer on the driving map. */
@Composable
internal fun LiveArrowMeshPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf("Loading Blender geometry…") }
    val surface = remember(context) { ArrowMeshSurface(context) { status = it } }
    DisposableEffect(surface, owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> surface.onResume()
                Lifecycle.Event.ON_PAUSE -> surface.onPause()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) surface.onPause()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            surface.onPause()
        }
    }
    Column {
        AndroidView(factory = { surface }, modifier = modifier)
        Text(status, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
    }
}

private class ArrowMeshSurface(context: Context, report: (String) -> Unit) : GLSurfaceView(context) {
    private val mesh = ArrowMeshRenderer(context.applicationContext) { message -> post { report(message) } }
    private var lastX = 0f
    private var lastY = 0f
    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8,8,8,8,16,0)
        setRenderer(mesh)
        renderMode = RENDERMODE_WHEN_DIRTY
        contentDescription = "Interactive original Blender navigation arrow. Drag to rotate."
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x; lastY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x-lastX; val dy = event.y-lastY
                lastX = event.x; lastY = event.y
                queueEvent { mesh.rotate(dx,dy) }
                requestRender()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
                return true
            }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}

private class ArrowMeshRenderer(private val context: Context, private val report: (String) -> Unit) : GLSurfaceView.Renderer {
    private var data: FloatBuffer? = null
    private var count = 0
    private var program = 0
    private var position = -1
    private var color = -1
    private var transform = -1
    private var yaw = 25f
    private var pitch = 0f
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val pv = FloatArray(16)
    private val mvp = FloatArray(16)
    fun rotate(dx: Float,dy: Float) {
        yaw = (yaw+dx*.5f)%360f
        pitch = (pitch+dy*.25f).coerceIn(-20f,35f)
    }
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(.015f,.025f,.035f,1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        program = 0
        runCatching {
            if (data == null) loadMesh()
            val vertex = compile(GLES20.GL_VERTEX_SHADER,
                "attribute vec3 aPosition; attribute vec3 aColor; uniform mat4 uMvp; varying vec3 vColor; void main(){ gl_Position=uMvp*vec4(aPosition,1.0); vColor=aColor; }")
            val fragment = compile(GLES20.GL_FRAGMENT_SHADER,
                "precision mediump float; varying vec3 vColor; void main(){ gl_FragColor=vec4(vColor,1.0); }")
            val id = GLES20.glCreateProgram()
            GLES20.glAttachShader(id,vertex); GLES20.glAttachShader(id,fragment)
            GLES20.glLinkProgram(id)
            val linked = IntArray(1)
            GLES20.glGetProgramiv(id,GLES20.GL_LINK_STATUS,linked,0)
            GLES20.glDeleteShader(vertex); GLES20.glDeleteShader(fragment)
            if (linked[0] != GLES20.GL_TRUE) { GLES20.glDeleteProgram(id); error("Mesh shader link failed") }
            position = GLES20.glGetAttribLocation(id,"aPosition")
            color = GLES20.glGetAttribLocation(id,"aColor")
            transform = GLES20.glGetUniformLocation(id,"uMvp")
            require(position >= 0 && color >= 0 && transform >= 0)
            program = id
            report("Live depth-tested mesh · ${count/3} triangles · drag to rotate")
        }.onFailure { report("Mesh preview unavailable · ${it.message.orEmpty().take(90)}") }
    }
    private fun compile(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id,source); GLES20.glCompileShader(id)
        val status = IntArray(1)
        GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,status,0)
        if (status[0] != GLES20.GL_TRUE) { GLES20.glDeleteShader(id); error("Mesh shader compile failed") }
        return id
    }
    private fun loadMesh() {
        val raw = context.assets.open("luma_arrow.json").use {
            require(it.available() in 1..400_000)
            it.bufferedReader().readText()
        }
        val json = JSONObject(raw)
        require(json.getInt("version")==1 && json.getString("kind")=="navigation-arrow")
        val tris = json.getJSONArray("triangles")
        require(tris.length() in 1..64)
        val buffer = ByteBuffer.allocateDirect(tris.length()*3*6*4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until tris.length()) {
            val tri = tris.getJSONArray(i)
            val points = tri.getJSONArray(0)
            val rgb = tri.getJSONArray(1)
            require(points.length()==3 && rgb.length()==3)
            val v = Array(3) { k -> FloatArray(3) { j -> points.getJSONArray(k).getDouble(j).toFloat().also { require(it.isFinite() && it in -10f..10f) } } }
            val ux=v[1][0]-v[0][0]; val uy=v[1][1]-v[0][1]; val uz=v[1][2]-v[0][2]
            val vx=v[2][0]-v[0][0]; val vy=v[2][1]-v[0][1]; val vz=v[2][2]-v[0][2]
            val nx=uy*vz-uz*vy; val ny=uz*vx-ux*vz; val nz=ux*vy-uy*vx
            val length=sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(.00001f)
            val light=.55f+.45f*((-.35f*nx-.35f*ny+.87f*nz)/length).coerceIn(0f,1f)
            val c=FloatArray(3) { j -> rgb.getDouble(j).toFloat().let { require(it.isFinite() && it in 0f..1f); sqrt(it)*light } }
            for (point in v) { buffer.put(point); buffer.put(c) }
        }
        buffer.position(0)
        count=tris.length()*3
        data=buffer
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0,0,width,height)
        val aspect=width.coerceAtLeast(1).toFloat()/height.coerceAtLeast(1)
        Matrix.perspectiveM(projection,0,45f,aspect,.1f,40f)
        Matrix.setLookAtM(view,0,0f,-7.5f,5.5f,0f,0f,.65f,0f,0f,1f)
        Matrix.multiplyMM(pv,0,projection,0,view,0)
    }
    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val buffer=data ?: return
        if (program==0) return
        Matrix.setIdentityM(model,0)
        Matrix.rotateM(model,0,pitch,1f,0f,0f)
        Matrix.rotateM(model,0,yaw,0f,0f,1f)
        Matrix.multiplyMM(mvp,0,pv,0,model,0)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(transform,1,false,mvp,0)
        buffer.position(0)
        GLES20.glVertexAttribPointer(position,3,GLES20.GL_FLOAT,false,24,buffer)
        buffer.position(3)
        GLES20.glVertexAttribPointer(color,3,GLES20.GL_FLOAT,false,24,buffer)
        GLES20.glEnableVertexAttribArray(position); GLES20.glEnableVertexAttribArray(color)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count)
        GLES20.glDisableVertexAttribArray(position); GLES20.glDisableVertexAttribArray(color)
    }
}
