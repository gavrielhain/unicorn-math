package com.holowindow.app.data

/** A color theme for the 3D scenes and the UI accents. Colors are linear RGB 0..1. */
class HoloTheme(
    val name: String,
    val primary: FloatArray,
    val secondary: FloatArray,
    val accent: FloatArray,
    val background: FloatArray,
) {
    /** ARGB int for Compose. */
    fun argb(c: FloatArray): Long {
        val r = (c[0].coerceIn(0f, 1f) * 255).toInt()
        val g = (c[1].coerceIn(0f, 1f) * 255).toInt()
        val b = (c[2].coerceIn(0f, 1f) * 255).toInt()
        return (0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
    }
}

object Themes {
    val all = listOf(
        HoloTheme("ניאון", floatArrayOf(0f, 0.9f, 1f), floatArrayOf(1f, 0.25f, 0.85f), floatArrayOf(1f, 0.9f, 0.3f), floatArrayOf(0.01f, 0.01f, 0.04f)),
        HoloTheme("שקיעה", floatArrayOf(1f, 0.45f, 0.15f), floatArrayOf(1f, 0.2f, 0.45f), floatArrayOf(1f, 0.85f, 0.4f), floatArrayOf(0.04f, 0.01f, 0.02f)),
        HoloTheme("מטריקס", floatArrayOf(0.15f, 1f, 0.35f), floatArrayOf(0.6f, 1f, 0.2f), floatArrayOf(0.9f, 1f, 0.9f), floatArrayOf(0f, 0.025f, 0.01f)),
        HoloTheme("קרח", floatArrayOf(0.45f, 0.75f, 1f), floatArrayOf(0.85f, 0.95f, 1f), floatArrayOf(0.4f, 1f, 0.95f), floatArrayOf(0.01f, 0.02f, 0.045f)),
        HoloTheme("סגול", floatArrayOf(0.65f, 0.35f, 1f), floatArrayOf(0.3f, 0.5f, 1f), floatArrayOf(1f, 0.5f, 0.9f), floatArrayOf(0.02f, 0.01f, 0.04f)),
    )

    fun get(i: Int) = all[i.coerceIn(0, all.size - 1)]
}
