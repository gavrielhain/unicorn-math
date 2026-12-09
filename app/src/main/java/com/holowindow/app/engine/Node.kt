package com.holowindow.app.engine

import android.opengl.Matrix
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Scene graph node: transform (translate, Euler rotate Y-X-Z in degrees, scale), optional mesh and
 * material, children, plus small built-in tap animations (bounce, spawn-in).
 */
open class Node(var mesh: Mesh? = null, var material: Material = Material()) {
    var name = ""
    var x = 0f; var y = 0f; var z = 0f
    var rx = 0f; var ry = 0f; var rz = 0f
    var sx = 1f; var sy = 1f; var sz = 1f
    var visible = true
    var pickRadius = 0f
    /** Offset of the tap sphere from the node origin, in local units (scaled, rotation ignored). */
    var pickOffset = Vec3.ZERO
    var userData: Any? = null
    val children = ArrayList<Node>()
    val world = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    /** Axis the bounce squash stretches along: 0 = x, 1 = y, 2 = z. */
    var bounceAxis = 1
    var bounceStrength = 0.35f
    private var bounceT = -1f
    private var spawnT = -1f

    private val local = FloatArray(16)

    fun add(child: Node): Node {
        children += child
        return child
    }

    fun setPos(px: Float, py: Float, pz: Float): Node {
        x = px; y = py; z = pz; return this
    }

    fun setScale(s: Float): Node {
        sx = s; sy = s; sz = s; return this
    }

    fun startBounce() { bounceT = 0f }
    fun startSpawn() { spawnT = 0f }
    val isBouncing get() = bounceT >= 0f

    fun update(dt: Float) {
        if (bounceT >= 0f) { bounceT += dt; if (bounceT > 1.6f) bounceT = -1f }
        if (spawnT >= 0f) { spawnT += dt; if (spawnT > 1.2f) spawnT = -1f }
        for (c in children) c.update(dt)
    }

    fun updateWorld(parent: FloatArray?) {
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, x, y, z)
        if (ry != 0f) Matrix.rotateM(local, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(local, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(local, 0, rz, 0f, 0f, 1f)

        var bx = 1f; var by = 1f; var bz = 1f
        if (bounceT >= 0f) {
            // Damped squash-and-stretch that preserves volume roughly.
            val s = bounceStrength * exp(-4.5f * bounceT) * sin(bounceT * 22f)
            val side = 1f - s * 0.5f
            when (bounceAxis) {
                0 -> { bx = 1f + s; by = side; bz = side }
                1 -> { by = 1f + s; bx = side; bz = side }
                else -> { bz = 1f + s; bx = side; by = side }
            }
        }
        var grow = 1f
        if (spawnT >= 0f) {
            // Elastic grow-in from zero.
            val t = spawnT / 1.2f
            grow = 1f - exp(-7f * t) * kotlin.math.cos(t * 14f)
            grow = max(grow, 0.001f)
        }
        Matrix.scaleM(local, 0, sx * bx * grow, sy * by * grow, sz * bz * grow)

        if (parent == null) local.copyInto(world) else Matrix.multiplyMM(world, 0, parent, 0, local, 0)
        for (c in children) c.updateWorld(world)
    }

    fun worldPos() = Vec3(world[12], world[13], world[14])

    fun pickCenter(): Vec3 {
        if (pickOffset == Vec3.ZERO) return worldPos()
        val s = worldScale()
        return worldPos() + pickOffset * s
    }

    /** Largest axis scale of the world matrix. */
    fun worldScale(): Float {
        val a = sqrt(world[0] * world[0] + world[1] * world[1] + world[2] * world[2])
        val b = sqrt(world[4] * world[4] + world[5] * world[5] + world[6] * world[6])
        val c = sqrt(world[8] * world[8] + world[9] * world[9] + world[10] * world[10])
        return max(a, max(b, c))
    }

    /** Visits this node and all visible descendants. */
    fun forEachVisible(action: (Node) -> Unit) {
        if (!visible) return
        action(this)
        for (c in children) c.forEachVisible(action)
    }
}
