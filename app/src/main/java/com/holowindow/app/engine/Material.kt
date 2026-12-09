package com.holowindow.app.engine

import kotlin.math.pow

enum class Blend { OPAQUE, ALPHA, ADDITIVE }

/**
 * Surface description consumed by the main shader. Colors are sRGB (0..1); the shader converts
 * them to linear. Roughness/metallic drive a normalized Blinn-Phong + Fresnel model.
 */
class Material(
    var mode: Int = Shaders.Mode.LIT,
    var color: FloatArray = floatArrayOf(1f, 1f, 1f, 1f),
    var color2: FloatArray = floatArrayOf(1f, 1f, 1f),
    var emissive: FloatArray = floatArrayOf(0f, 0f, 0f),
    /** Reflectance: 0.5 = F0 of 0.04 (most dielectrics). */
    var specular: Float = 0.5f,
    /** Legacy Phong exponent; when > 0 it overrides [roughness]. */
    var shininess: Float = -1f,
    var roughness: Float = 0.6f,
    var metallic: Float = 0f,
    var rim: FloatArray = floatArrayOf(0f, 0f, 0f, 3f),
    var params: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
    var params2: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
    var blend: Blend = Blend.OPAQUE,
    var doubleSided: Boolean = false,
    var depthWrite: Boolean = true,
    var fog: Boolean = true,
    var waveMode: Int = 0,
    var wave: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
    var alpha: Float = 1f,
    /** Texture coordinates from world (static architecture) or local space (moving props). */
    var localTex: Boolean = false,
    /** Use the mesh UVs (in cm) instead of planar projection, e.g. for curved vaults. */
    var uvTex: Boolean = false,
    /** Strength of the procedural bump map (0 = off). */
    var bump: Float = 1f,
    var castShadow: Boolean = true,
    var receiveShadow: Boolean = true,
    /** Coplanar decal (rugs, blobs): drawn with polygon offset to avoid z-fighting. */
    var decal: Boolean = false,
) {
    val effectiveRoughness: Float
        get() = if (shininess > 0f) (2f / (shininess + 2f)).pow(0.25f) else roughness

    fun copy() = Material(
        mode, color.copyOf(), color2.copyOf(), emissive.copyOf(), specular, shininess, roughness, metallic,
        rim.copyOf(), params.copyOf(), params2.copyOf(), blend, doubleSided, depthWrite, fog, waveMode,
        wave.copyOf(), alpha, localTex, uvTex, bump, castShadow, receiveShadow, decal,
    )

    companion object {
        fun lit(r: Float, g: Float, b: Float, specular: Float = 0.5f, shininess: Float = 24f) =
            Material(color = floatArrayOf(r, g, b, 1f), specular = specular * 2f, shininess = shininess)

        fun pbr(r: Float, g: Float, b: Float, roughness: Float = 0.6f, metallic: Float = 0f) =
            Material(color = floatArrayOf(r, g, b, 1f), roughness = roughness, metallic = metallic)

        fun glow(r: Float, g: Float, b: Float, a: Float = 1f) = Material(
            mode = Shaders.Mode.UNLIT, color = floatArrayOf(r, g, b, a),
            blend = Blend.ADDITIVE, depthWrite = false, castShadow = false,
        )

        /** Bright emissive surface (lamp bulbs, light panels, flames). [intensity] is in HDR units. */
        fun emissive(r: Float, g: Float, b: Float, intensity: Float) = Material(
            mode = Shaders.Mode.UNLIT, color = floatArrayOf(0f, 0f, 0f, 1f),
            emissive = floatArrayOf(r * intensity, g * intensity, b * intensity), castShadow = false,
        )

        fun textured(mode: Int, c1: FloatArray, c2: FloatArray, params: FloatArray, roughness: Float = 0.6f, bump: Float = 1f) =
            Material(mode = mode, color = floatArrayOf(c1[0], c1[1], c1[2], 1f), color2 = c2.copyOf(), params = params, roughness = roughness, bump = bump)

        fun shadowBlob(strength: Float = 0.55f) = Material(
            mode = Shaders.Mode.BLOB, color = floatArrayOf(0f, 0f, 0f, strength),
            blend = Blend.ALPHA, depthWrite = false, fog = false, castShadow = false, decal = true,
        )

        /** Soft additive light shaft (cone mesh with uv.y = 0 at the apex). */
        fun beam(r: Float, g: Float, b: Float, strength: Float) = Material(
            mode = Shaders.Mode.BEAM, color = floatArrayOf(r, g, b, 1f), params = floatArrayOf(strength, 0f, 0f, 0f),
            blend = Blend.ADDITIVE, depthWrite = false, doubleSided = true, castShadow = false,
        )
    }
}

enum class LightType { NONE, DIRECTIONAL, SPOT, POINT }

/** An unshadowed point or spot light. Color is linear HDR intensity (falls off with 1/d^2 in cm). */
class PointLight(
    var x: Float, var y: Float, var z: Float,
    val color: FloatArray,
    var range: Float,
    /** Spot direction (travel direction) and outer cone half-angle in degrees; >= 180 is omni. */
    var dir: Vec3 = Vec3(0f, -1f, 0f),
    var coneDeg: Float = 180f,
    var intensity: Float = 1f,
)

/** Per-scene lighting, shadows, ambient occlusion, fog and post-processing settings. */
class Environment {
    /** sRGB background / fog colors. */
    val clearColor = floatArrayOf(0f, 0f, 0f)
    val fogColor = floatArrayOf(0f, 0f, 0f)
    var fogDensity = 0f
    var fogStart = 40f

    /** Hemisphere ambient, linear. */
    val sky = floatArrayOf(0.05f, 0.05f, 0.06f)
    val ground = floatArrayOf(0.03f, 0.03f, 0.03f)

    // Main (shadow-casting) light.
    var mainType = LightType.DIRECTIONAL
    var mainPos = Vec3(0f, 0f, 0f)
    /** Direction the light travels (e.g. (0,-1,0) for light shining straight down). */
    var mainDir = Vec3(-0.3f, -0.6f, -0.6f).normalized()
    val mainColor = floatArrayOf(1f, 1f, 1f)
    var mainConeOuterDeg = 60f
    var mainConeInnerDeg = 40f
    var mainRange = 1000f

    // Shadow map coverage.
    var shadows = true
    /** Directional lights: sphere that the orthographic shadow box must contain. */
    var shadowCenter = Vec3(0f, 0f, -15f)
    var shadowRadius = 30f
    /** Spot lights: near/far of the shadow frustum (the FOV comes from the cone). */
    var shadowNear = 2f
    var shadowFar = 1000f
    /** PCF kernel radius in shadow-map texels. */
    var shadowSoftness = 2.5f
    var shadowNormalOffset = 0.05f

    // Unshadowed fill light (directional).
    var fillDir = Vec3(0.5f, -0.3f, -0.5f).normalized()
    val fillColor = floatArrayOf(0f, 0f, 0f)

    val points = ArrayList<PointLight>()

    // Fake ambient occlusion.
    val aoPlanes = ArrayList<FloatArray>()
    var aoPlaneRadius = 3f
    val aoSpheres = ArrayList<FloatArray>()

    // Post-processing.
    var exposure = 1f
    var bloomStrength = 0.6f
    var bloomThreshold = 1.0f
    var vignette = 0.25f

    /** Adds the AO planes of an axis-aligned room: x in [x0,x1], y in [y0,y1], z in [z0, front]. */
    fun addRoomAo(x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, radius: Float) {
        aoPlanes += floatArrayOf(0f, 1f, 0f, -y0)
        aoPlanes += floatArrayOf(0f, -1f, 0f, y1)
        aoPlanes += floatArrayOf(1f, 0f, 0f, -x0)
        aoPlanes += floatArrayOf(-1f, 0f, 0f, x1)
        aoPlanes += floatArrayOf(0f, 0f, 1f, -z0)
        aoPlaneRadius = radius
    }

    fun addAoSphere(x: Float, y: Float, z: Float, r: Float) {
        aoSpheres += floatArrayOf(x, y, z, r)
    }

    /** Sets a directional main light from a direction *toward* the light (legacy convention). */
    fun setSun(towardLight: FloatArray, color: FloatArray) {
        mainType = LightType.DIRECTIONAL
        mainDir = -Vec3(towardLight[0], towardLight[1], towardLight[2]).normalized()
        color.copyInto(mainColor)
    }

    fun setFill(towardLight: FloatArray, color: FloatArray) {
        fillDir = -Vec3(towardLight[0], towardLight[1], towardLight[2]).normalized()
        color.copyInto(fillColor)
    }

    fun setAmbient(sky: FloatArray, ground: FloatArray = sky) {
        sky.copyInto(this.sky); ground.copyInto(this.ground)
    }
}
