package com.unicornmath.app.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import com.unicornmath.app.ui.theme.UnicornTheme
import org.junit.Assume
import java.io.File

/** Renders [content] in the test activity and saves the window as a PNG (development aid). */
fun AndroidComposeTestRule<*, ComponentActivity>.shot(name: String, advanceMs: Long = 1200, content: @Composable () -> Unit) {
    Assume.assumeTrue(System.getProperty("screenshots") == "true")
    mainClock.autoAdvance = false
    setContent { UnicornTheme { content() } }
    mainClock.advanceTimeBy(advanceMs)
    waitForIdle()
    val view = activity.window.decorView
    val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bmp))
    val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
    File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
