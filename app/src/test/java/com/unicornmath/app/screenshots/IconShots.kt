package com.unicornmath.app.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import androidx.test.core.app.ApplicationProvider
import com.unicornmath.app.R
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class IconShots {
    @Test fun icon() {
        Assume.assumeTrue(System.getProperty("screenshots") == "true")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val size = 432
        val bmp = Bitmap.createBitmap(size * 2, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Round mask like a launcher.
        c.save()
        c.clipPath(Path().apply { addCircle(size / 2f, size / 2f, size * 0.33f * 1.5f, Path.Direction.CW) })
        for (id in listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
            ctx.getDrawable(id)!!.apply { setBounds(0, 0, size, size); draw(c) }
        }
        c.restore()
        c.translate(size.toFloat(), 0f)
        ctx.getDrawable(R.drawable.ic_launcher_monochrome)!!.apply { setBounds(0, 0, size, size); draw(c) }
        val dir = File(System.getProperty("screenshotDir") ?: "screenshots").apply { mkdirs() }
        File(dir, "icon.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
