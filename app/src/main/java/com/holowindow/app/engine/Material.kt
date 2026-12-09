package com.holowindow.app.engine

enum class Blend { OPAQUE, ALPHA, ADDITIVE }

/** Surface description consumed by the main shader. */
class Material(
    var mode: Int = Shaders.Mode.LIT,
    var color: FloatArray = floatArrayOf(1f, 1f, 1f, 1f),
    var color2: FloatArray = floatArrayOf(1f, 1f, 1f),
    var emissive: FloatArray = floatArrayOf(0f, 0f, 0f),
    var specular: Float = 0.25f,
    var shininess: Float = 24f,
    var rim: FloatArray = floatArrayOf(0f, 0f, 0f, 3f),
    var params: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
    var blend: Blend = Blend.OPAQUE,
    var doubleSided: Boolean = false,
    var depthWrite: Boolean = true,
    var fog: Boolean = true,
    var waveMode: Int = 0,
    var wave: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
    var alpha: Float = 1f,
) {
    fun copy() = Material(
        mode, color.copyOf(), color2.copyOf(), emissive.copyOf(), specular, shininess, rim.copyOf(),
        params.copyOf(), blend, doubleSided, depthWrite, fog, waveMode, wave.copyOf(), alpha,
    )

    companion object {
        fun lit(r: Float, g: Float, b: Float, specular: Float = 0.25f, shininess: Float = 24f) =
            Material(color = floatArrayOf(r, g, b, 1f), specular = specular, shininess = shininess)

        fun glow(r: Float, g: Float, b: Float, a: Float = 1f) = Material(
            mode = Shaders.Mode.UNLIT, color = floatArrayOf(r, g, b, a),
            blend = Blend.ADDITIVE, depthWrite = false,
        )

        fun shadowBlob(strength: Float = 0.55f) = Material(
            mode = Shaders.Mode.BLOB, color = floatArrayOf(0f, 0f, 0f, strength),
            blend = Blend.ALPHA, depthWrite = false, fog = false,
        )
    }
}

/** Per-scene lighting and atmosphere. */
class Environment {
    val clearColor = floatArrayOf(0f, 0f, 0f)
    val ambient = floatArrayOf(0.18f, 0.18f, 0.22f)
    val lightDir0 = floatArrayOf(0.3f, 0.8f, 0.6f)
    val lightColor0 = floatArrayOf(0.9f, 0.9f, 0.9f)
    val lightDir1 = floatArrayOf(-0.5f, -0.3f, 0.4f)
    val lightColor1 = floatArrayOf(0f, 0f, 0f)
    val pointPos = floatArrayOf(0f, 0f, 0f)
    val pointColor = floatArrayOf(0f, 0f, 0f)
    var pointRange = 0f
    val fogColor = floatArrayOf(0f, 0f, 0f)
    var fogDensity = 0f
    var fogStart = 40f
    var vignette = 0.55f
}
