package com.holowindow.app.engine

import com.holowindow.app.data.HoloTheme

/** Physical window parameters handed to every scene when it is built. */
class SceneContext(
    val widthCm: Float,
    val heightCm: Float,
    val depthScale: Float,
    val theme: HoloTheme,
    /** Screen pixels per centimeter (for sizing point sprites in pixels). */
    val pxPerCm: Float,
)

/**
 * Base class for the 3D scenes. World space is in centimeters: the physical screen is the
 * rectangle [-W/2, W/2] x [-H/2, H/2] on the plane z = 0, +z points toward the viewer, so
 * negative z is "behind the glass" and positive z pops out in front of it.
 */
abstract class Scene(val ctx: SceneContext) {
    val root = Node()
    val env = Environment()
    val batches = ArrayList<PointBatch>()
    val particles = ParticleSystem(900)

    protected val w get() = ctx.widthCm
    protected val h get() = ctx.heightCm

    private val meshes = ArrayList<Mesh>()
    private val respawns = ArrayList<Pair<Node, FloatArray>>()

    /** Creates a GPU mesh owned by this scene (released with it). */
    protected fun mesh(data: MeshData): Mesh = Mesh(data).also { meshes += it }

    /**
     * Adds world-space geometry as a node placed at the geometry's center, so frustum culling and
     * per-object light selection work on a tight bounding sphere.
     */
    protected fun addStatic(data: MeshData, material: Material, parent: Node = root): Node {
        val c = data.center()
        val node = Node(mesh(data.translated(-c.x, -c.y, -c.z)), material)
        node.setPos(c.x, c.y, c.z)
        parent.add(node)
        return node
    }

    protected fun batch(capacity: Int, style: Int): PointBatch = PointBatch(capacity, style).also { batches += it }

    abstract fun build()

    protected open fun update(dt: Float, time: Float, eye: Vec3) {}

    open fun onTap(hit: Node?, origin: Vec3, dir: Vec3, time: Float) {}

    fun step(dt: Float, time: Float, eye: Vec3) {
        update(dt, time, eye)
        val it = respawns.iterator()
        while (it.hasNext()) {
            val (node, timer) = it.next()
            timer[0] -= dt
            if (timer[0] <= 0f) {
                node.visible = true
                node.startSpawn()
                it.remove()
            }
        }
        root.update(dt)
        root.updateWorld(null)
        particles.update(dt)
    }

    /** Hides [node], bursts it into particles and brings it back after [respawnDelay] seconds. */
    fun explode(node: Node, color: FloatArray, count: Int = 80, speed: Float = 16f, respawnDelay: Float = 1.4f) {
        if (!node.visible) return
        val pos = node.pickCenter()
        val r = node.pickRadius * node.worldScale()
        particles.burst(pos, color, count, speed, particleSize = maxOf(0.25f, r * 0.3f))
        particles.burst(pos, floatArrayOf(1f, 1f, 1f), count / 4, speed * 0.6f, particleSize = maxOf(0.2f, r * 0.2f), lifeTime = 0.5f)
        node.visible = false
        respawns += node to floatArrayOf(respawnDelay)
    }

    /** Finds the nearest tappable node hit by the ray. */
    fun pick(origin: Vec3, dir: Vec3): Node? {
        var best: Node? = null
        var bestT = Float.MAX_VALUE
        root.forEachVisible { n ->
            if (n.pickRadius > 0f) {
                // Slightly generous hit radius so small objects are easy to tap.
                val t = raySphere(origin, dir, n.pickCenter(), n.pickRadius * n.worldScale() * 1.35f)
                if (t > 0f && t < bestT) { bestT = t; best = n }
            }
        }
        return best
    }

    fun release() {
        for (m in meshes) m.release()
        meshes.clear()
        for (b in batches) b.release()
        particles.batch.release()
    }
}
