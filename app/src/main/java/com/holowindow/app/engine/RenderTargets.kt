package com.holowindow.app.engine

import android.opengl.GLES30
import android.util.Log

/** Rendering quality presets (user setting). */
enum class Quality(val maxLongSide: Int, val msaa: Int, val shadowSize: Int, val shadows: Boolean, val bloom: Boolean, val shadowTaps: Float) {
    HIGH(1920, 4, 2048, true, true, 1f),
    MEDIUM(1440, 4, 1024, true, true, 0.8f),
    LOW(1080, 2, 1024, false, false, 0.6f),
}

/**
 * Off-screen targets: a multisampled HDR scene buffer, its resolved texture, the bloom mip chain
 * and the shadow map. Falls back from RGBA16F to RGB10_A2 / RGBA8 when float rendering is missing.
 */
class RenderTargets {
    var width = 0; private set
    var height = 0; private set
    var samples = 0; private set
    var hdr = false; private set
    /** Scale applied to shader output so LDR fallbacks keep some headroom above 1.0. */
    var outScale = 1f; private set
    var formatName = ""; private set

    var sceneFbo = 0; private set
    private var sceneColorRb = 0
    private var sceneDepthRb = 0
    var resolveFbo = 0; private set
    var resolveTex = 0; private set

    val bloomTex = IntArray(LEVELS)
    val bloomFbo = IntArray(LEVELS)
    val bloomW = IntArray(LEVELS)
    val bloomH = IntArray(LEVELS)
    var bloomLevels = 0; private set

    var shadowFbo = 0; private set
    var shadowTex = 0; private set
    var shadowSize = 0; private set

    private class Format(val name: String, val internal: Int, val format: Int, val type: Int, val outScale: Float, val hdr: Boolean)

    fun create(w: Int, h: Int, quality: Quality) {
        release()
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)

        val ext = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        val formats = ArrayList<Format>()
        if (ext.contains("GL_EXT_color_buffer_half_float") || ext.contains("GL_EXT_color_buffer_float")) {
            formats += Format("RGBA16F", GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, 1f, true)
        }
        formats += Format("RGB10_A2", GLES30.GL_RGB10_A2, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_INT_2_10_10_10_REV, 0.25f, false)
        formats += Format("RGBA8", GLES30.GL_RGBA8, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, 0.25f, false)

        val maxSamples = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_MAX_SAMPLES, maxSamples, 0)
        val wantSamples = minOf(quality.msaa, maxSamples[0])

        var ok = false
        loop@ for (f in formats) {
            for (s in listOf(wantSamples, 0).distinct()) {
                if (tryCreateScene(f, s)) {
                    ok = true
                    break@loop
                }
                releaseScene()
            }
        }
        if (!ok) Log.e(TAG, "No usable scene render target")

        // Bloom chain at half resolution and below.
        val f = if (hdr) formats.first() else formats.first { it.outScale == outScale && it.name == formatName }
        var bw = width / 2
        var bh = height / 2
        bloomLevels = 0
        for (i in 0 until LEVELS) {
            if (bw < 8 || bh < 8) break
            bloomW[i] = bw; bloomH[i] = bh
            bloomTex[i] = texture(bw, bh, f.internal, f.format, f.type, GLES30.GL_LINEAR)
            bloomFbo[i] = fboWithTexture(bloomTex[i])
            bloomLevels++
            bw /= 2; bh /= 2
        }

        // Shadow map (always allocated so the shadow sampler is always valid).
        shadowSize = if (quality.shadows) quality.shadowSize else 16
        shadowTex = genTexture()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, shadowSize, shadowSize, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL)
        val ids = IntArray(1)
        GLES30.glGenFramebuffers(1, ids, 0)
        shadowFbo = ids[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        Log.i(TAG, "Targets ${width}x$height $formatName msaa=$samples shadow=$shadowSize bloom=$bloomLevels")
    }

    private fun tryCreateScene(f: Format, s: Int): Boolean {
        val rb = IntArray(2)
        GLES30.glGenRenderbuffers(2, rb, 0)
        sceneColorRb = rb[0]; sceneDepthRb = rb[1]
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneColorRb)
        if (s > 0) GLES30.glRenderbufferStorageMultisample(GLES30.GL_RENDERBUFFER, s, f.internal, width, height)
        else GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, f.internal, width, height)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneDepthRb)
        if (s > 0) GLES30.glRenderbufferStorageMultisample(GLES30.GL_RENDERBUFFER, s, GLES30.GL_DEPTH_COMPONENT24, width, height)
        else GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, width, height)
        val ids = IntArray(1)
        GLES30.glGenFramebuffers(1, ids, 0)
        sceneFbo = ids[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_RENDERBUFFER, sceneColorRb)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, sceneDepthRb)
        val st1 = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)

        resolveTex = texture(width, height, f.internal, f.format, f.type, GLES30.GL_LINEAR)
        resolveFbo = fboWithTexture(resolveTex)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, resolveFbo)
        val st2 = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glGetError() // clear errors from unsupported formats
        if (st1 != GLES30.GL_FRAMEBUFFER_COMPLETE || st2 != GLES30.GL_FRAMEBUFFER_COMPLETE) return false
        samples = s
        hdr = f.hdr
        outScale = f.outScale
        formatName = f.name
        return true
    }

    private fun genTexture(): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        return ids[0]
    }

    private fun texture(w: Int, h: Int, internal: Int, format: Int, type: Int, filter: Int): Int {
        val t = genTexture()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internal, w, h, 0, format, type, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, filter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, filter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return t
    }

    private fun fboWithTexture(tex: Int): Int {
        val ids = IntArray(1)
        GLES30.glGenFramebuffers(1, ids, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, ids[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, tex, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return ids[0]
    }

    private fun releaseScene() {
        if (sceneFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(sceneFbo), 0)
        if (sceneColorRb != 0) GLES30.glDeleteRenderbuffers(2, intArrayOf(sceneColorRb, sceneDepthRb), 0)
        if (resolveFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(resolveFbo), 0)
        if (resolveTex != 0) GLES30.glDeleteTextures(1, intArrayOf(resolveTex), 0)
        sceneFbo = 0; sceneColorRb = 0; sceneDepthRb = 0; resolveFbo = 0; resolveTex = 0
    }

    fun release() {
        releaseScene()
        for (i in 0 until bloomLevels) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(bloomFbo[i]), 0)
            GLES30.glDeleteTextures(1, intArrayOf(bloomTex[i]), 0)
        }
        bloomLevels = 0
        if (shadowFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
        if (shadowTex != 0) GLES30.glDeleteTextures(1, intArrayOf(shadowTex), 0)
        shadowFbo = 0; shadowTex = 0
    }

    companion object {
        private const val TAG = "RenderTargets"
        const val LEVELS = 5
    }
}
