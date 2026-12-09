package com.holowindow.app.engine

import android.opengl.GLES30
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * CPU-side mesh data. Interleaved vertex layout (12 floats):
 * position(3) normal(3) uv(2) color(4).
 */
class MeshData(val vertices: FloatArray, val indices: IntArray) {
    val vertexCount: Int get() = vertices.size / STRIDE

    /** Returns a copy with positions transformed by [m] and normals by its inverse-transpose. */
    fun transformed(m: FloatArray): MeshData {
        val inv = FloatArray(16)
        val nm = FloatArray(16)
        Matrix.invertM(inv, 0, m, 0)
        Matrix.transposeM(nm, 0, inv, 0)
        val out = vertices.copyOf()
        val tmpIn = FloatArray(4)
        val tmpOut = FloatArray(4)
        for (i in 0 until vertexCount) {
            val o = i * STRIDE
            tmpIn[0] = out[o]; tmpIn[1] = out[o + 1]; tmpIn[2] = out[o + 2]; tmpIn[3] = 1f
            Matrix.multiplyMV(tmpOut, 0, m, 0, tmpIn, 0)
            out[o] = tmpOut[0]; out[o + 1] = tmpOut[1]; out[o + 2] = tmpOut[2]
            tmpIn[0] = out[o + 3]; tmpIn[1] = out[o + 4]; tmpIn[2] = out[o + 5]; tmpIn[3] = 0f
            Matrix.multiplyMV(tmpOut, 0, nm, 0, tmpIn, 0)
            val n = Vec3(tmpOut[0], tmpOut[1], tmpOut[2]).normalized()
            out[o + 3] = n.x; out[o + 4] = n.y; out[o + 5] = n.z
        }
        return MeshData(out, indices.copyOf())
    }

    /** Returns a copy with every vertex color set to (r, g, b, a). */
    fun colored(r: Float, g: Float, b: Float, a: Float = 1f): MeshData {
        val out = vertices.copyOf()
        for (i in 0 until vertexCount) {
            val o = i * STRIDE + 8
            out[o] = r; out[o + 1] = g; out[o + 2] = b; out[o + 3] = a
        }
        return MeshData(out, indices.copyOf())
    }

    /** Center of the axis-aligned bounding box. */
    fun center(): Vec3 {
        if (vertexCount == 0) return Vec3.ZERO
        var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var z0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        for (i in 0 until vertexCount) {
            val o = i * STRIDE
            x0 = minOf(x0, vertices[o]); x1 = maxOf(x1, vertices[o])
            y0 = minOf(y0, vertices[o + 1]); y1 = maxOf(y1, vertices[o + 1])
            z0 = minOf(z0, vertices[o + 2]); z1 = maxOf(z1, vertices[o + 2])
        }
        return Vec3((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)
    }

    fun translated(dx: Float, dy: Float, dz: Float): MeshData {
        val out = vertices.copyOf()
        for (i in 0 until vertexCount) {
            val o = i * STRIDE
            out[o] += dx; out[o + 1] += dy; out[o + 2] += dz
        }
        return MeshData(out, indices)
    }

    /** Returns a copy with every UV set to (u, v) (e.g. -1 to mark non-spine faces). */
    fun withUv(u: Float, v: Float): MeshData {
        val out = vertices.copyOf()
        for (i in 0 until vertexCount) {
            val o = i * STRIDE + 6
            out[o] = u; out[o + 1] = v
        }
        return MeshData(out, indices)
    }

    companion object {
        const val STRIDE = 12

        fun merge(parts: List<MeshData>): MeshData {
            val vSize = parts.sumOf { it.vertices.size }
            val iSize = parts.sumOf { it.indices.size }
            val v = FloatArray(vSize)
            val idx = IntArray(iSize)
            var vo = 0
            var io = 0
            var base = 0
            for (p in parts) {
                p.vertices.copyInto(v, vo)
                for (k in p.indices.indices) idx[io + k] = p.indices[k] + base
                vo += p.vertices.size
                io += p.indices.size
                base += p.vertexCount
            }
            return MeshData(v, idx)
        }
    }
}

/** Growable buffers used by the procedural geometry generators. */
class MeshBuilder {
    private var v = FloatArray(1024)
    private var vSize = 0
    private var idx = IntArray(1024)
    private var iSize = 0
    val vertexCount: Int get() = vSize / MeshData.STRIDE

    fun vertex(
        px: Float, py: Float, pz: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float = 0f, w: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f,
    ): Int {
        if (vSize + MeshData.STRIDE > v.size) v = v.copyOf(v.size * 2)
        v[vSize++] = px; v[vSize++] = py; v[vSize++] = pz
        v[vSize++] = nx; v[vSize++] = ny; v[vSize++] = nz
        v[vSize++] = u; v[vSize++] = w
        v[vSize++] = r; v[vSize++] = g; v[vSize++] = b; v[vSize++] = a
        return vertexCount - 1
    }

    fun tri(a: Int, b: Int, c: Int) {
        if (iSize + 3 > idx.size) idx = idx.copyOf(idx.size * 2)
        idx[iSize++] = a; idx[iSize++] = b; idx[iSize++] = c
    }

    fun quad(a: Int, b: Int, c: Int, d: Int) {
        tri(a, b, c); tri(a, c, d)
    }

    /** Adds a triangle, flipping its winding if needed so it faces along the stored vertex normals. */
    fun triAuto(a: Int, b: Int, c: Int) {
        val pa = pos(a); val pb = pos(b); val pc = pos(c)
        val faceN = (pb - pa).cross(pc - pa)
        val o = a * MeshData.STRIDE
        val n = Vec3(v[o + 3], v[o + 4], v[o + 5])
        if (faceN.dot(n) >= 0f) tri(a, b, c) else tri(a, c, b)
    }

    fun quadAuto(a: Int, b: Int, c: Int, d: Int) {
        triAuto(a, b, c); triAuto(a, c, d)
    }

    private fun pos(i: Int): Vec3 {
        val o = i * MeshData.STRIDE
        return Vec3(v[o], v[o + 1], v[o + 2])
    }

    fun build() = MeshData(v.copyOf(vSize), idx.copyOf(iSize))
}

/** A GPU mesh (VAO + VBO + IBO). Must be created and drawn on the GL thread. */
class Mesh(data: MeshData, val primitive: Int = GLES30.GL_TRIANGLES) {
    private val vao = IntArray(1)
    private val buffers = IntArray(2)
    val indexCount = data.indices.size

    /** Radius of the bounding sphere around the local origin. */
    val radius: Float

    init {
        var r = 0f
        for (i in 0 until data.vertexCount) {
            val o = i * MeshData.STRIDE
            val l = Vec3(data.vertices[o], data.vertices[o + 1], data.vertices[o + 2]).length()
            if (l > r) r = l
        }
        radius = r

        val vb = ByteBuffer.allocateDirect(data.vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vb.put(data.vertices).position(0)
        val ib = ByteBuffer.allocateDirect(data.indices.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
        ib.put(data.indices).position(0)

        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(2, buffers, 0)
        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffers[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.indices.size * 4, ib, GLES30.GL_STATIC_DRAW)
        val stride = MeshData.STRIDE * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, stride, 32)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao[0])
        GLES30.glDrawElements(primitive, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, buffers, 0)
        GLES30.glDeleteVertexArrays(1, vao, 0)
    }
}
