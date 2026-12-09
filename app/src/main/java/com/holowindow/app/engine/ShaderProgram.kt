package com.holowindow.app.engine

import android.opengl.GLES30
import android.util.Log

/** A linked GLSL program with a cached uniform location lookup. */
class ShaderProgram(vertexSrc: String, fragmentSrc: String) {
    val id: Int
    private val locations = HashMap<String, Int>()

    init {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        id = GLES30.glCreateProgram()
        GLES30.glAttachShader(id, vs)
        GLES30.glAttachShader(id, fs)
        GLES30.glLinkProgram(id)
        val status = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(id)
            Log.e(TAG, "Program link failed: $log")
            throw RuntimeException("Program link failed: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val status = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(s)
            Log.e(TAG, "Shader compile failed: $log")
            throw RuntimeException("Shader compile failed: $log")
        }
        return s
    }

    fun use() = GLES30.glUseProgram(id)

    fun loc(name: String): Int = locations.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }

    fun set1i(name: String, v: Int) = GLES30.glUniform1i(loc(name), v)
    fun set1f(name: String, v: Float) = GLES30.glUniform1f(loc(name), v)
    fun set2f(name: String, a: Float, b: Float) = GLES30.glUniform2f(loc(name), a, b)
    fun set3f(name: String, a: Float, b: Float, c: Float) = GLES30.glUniform3f(loc(name), a, b, c)
    fun set3f(name: String, v: FloatArray) = GLES30.glUniform3f(loc(name), v[0], v[1], v[2])
    fun set3f(name: String, v: Vec3) = GLES30.glUniform3f(loc(name), v.x, v.y, v.z)
    fun set4f(name: String, v: FloatArray) = GLES30.glUniform4f(loc(name), v[0], v[1], v[2], v[3])
    fun set4f(name: String, a: Float, b: Float, c: Float, d: Float) = GLES30.glUniform4f(loc(name), a, b, c, d)
    fun setMat4(name: String, m: FloatArray) = GLES30.glUniformMatrix4fv(loc(name), 1, false, m, 0)
    fun setMat3(name: String, m: FloatArray) = GLES30.glUniformMatrix3fv(loc(name), 1, false, m, 0)
    fun set1fv(name: String, count: Int, v: FloatArray) { if (count > 0) GLES30.glUniform1fv(loc(name), count, v, 0) }
    fun set3fv(name: String, count: Int, v: FloatArray) { if (count > 0) GLES30.glUniform3fv(loc(name), count, v, 0) }
    fun set4fv(name: String, count: Int, v: FloatArray) { if (count > 0) GLES30.glUniform4fv(loc(name), count, v, 0) }
    fun set2f(name: String, v: FloatArray) = GLES30.glUniform2f(loc(name), v[0], v[1])

    companion object {
        private const val TAG = "HoloShader"
    }
}
