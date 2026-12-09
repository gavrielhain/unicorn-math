package com.holowindow.app

import android.app.Activity
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Bundle
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Milestone 1: a minimal GL ES 3.0 rotating cube to verify the build pipeline. */
class MainActivity : Activity() {
    private lateinit var glView: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setRenderer(CubeRenderer())
        }
        setContentView(glView)
    }

    override fun onResume() { super.onResume(); glView.onResume() }
    override fun onPause() { glView.onPause(); super.onPause() }
}

private class CubeRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val tmp = FloatArray(16)
    private val vbo = IntArray(1)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.02f, 0.02f, 0.06f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        val vs = """#version 300 es
            layout(location=0) in vec3 aPos;
            layout(location=1) in vec3 aCol;
            uniform mat4 uMvp;
            out vec3 vCol;
            void main(){ vCol = aCol; gl_Position = uMvp * vec4(aPos,1.0); }"""
        val fs = """#version 300 es
            precision mediump float;
            in vec3 vCol; out vec4 o;
            void main(){ o = vec4(vCol,1.0); }"""
        program = GLES30.glCreateProgram()
        for ((type, src) in listOf(GLES30.GL_VERTEX_SHADER to vs, GLES30.GL_FRAGMENT_SHADER to fs)) {
            val s = GLES30.glCreateShader(type)
            GLES30.glShaderSource(s, src)
            GLES30.glCompileShader(s)
            GLES30.glAttachShader(program, s)
        }
        GLES30.glLinkProgram(program)

        val faces = arrayOf(
            floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f), floatArrayOf(1f, 0f, 0f),
            floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, -1f, 0f)
        )
        val colors = arrayOf(
            floatArrayOf(0f, 0.9f, 1f), floatArrayOf(1f, 0.3f, 0.85f), floatArrayOf(0.5f, 0.2f, 1f),
            floatArrayOf(0.2f, 1f, 0.5f), floatArrayOf(1f, 0.8f, 0.2f), floatArrayOf(1f, 0.3f, 0.3f)
        )
        val data = ArrayList<Float>()
        for (f in faces.indices) {
            val n = faces[f]
            // Two tangent vectors for this face.
            val u = if (n[1] != 0f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(-n[2], 0f, n[0])
            val v = floatArrayOf(n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
            val corners = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)
            for ((a, b) in corners) {
                for (k in 0..2) data += n[k] + a * u[k] + b * v[k]
                for (k in 0..2) data += colors[f][k]
            }
        }
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data.toFloatArray()).position(0)
        GLES30.glGenBuffers(1, vbo, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        Matrix.perspectiveM(proj, 0, 45f, width.toFloat() / height, 0.1f, 100f)
        Matrix.setLookAtM(view, 0, 0f, 0f, 7f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val t = (SystemClock.uptimeMillis() % 100000L) / 1000f
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, t * 50f, 0.4f, 1f, 0.2f)
        Matrix.multiplyMM(tmp, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, proj, 0, tmp, 0)
        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program, "uMvp"), 1, false, mvp, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 24, 0)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 24, 12)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
    }
}
