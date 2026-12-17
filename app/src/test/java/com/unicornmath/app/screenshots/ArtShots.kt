package com.unicornmath.app.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.unicornmath.app.art.Area
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.art.UnicornPose
import com.unicornmath.app.art.drawHome
import com.unicornmath.app.art.drawUnicorn
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ArtShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun unicornStages() = rule.shot("unicorn_stages") {
        Column {
            Row {
                for (s in 0..1) Canvas(Modifier.size(200.dp)) { drawUnicorn(UnicornLook(stage = s), UnicornPose(time = 1f), Offset.Zero, size.width) }
            }
            Row {
                Canvas(Modifier.size(200.dp)) { drawUnicorn(UnicornLook(stage = 2, body = Color(0xFFFFE4F2), hat = "crown", glasses = "heart", neck = "beads", saddle = "pink"), UnicornPose(time = 2f, happy = 1f), Offset.Zero, size.width) }
                Canvas(Modifier.size(200.dp)) { drawUnicorn(UnicornLook(stage = 3, body = Color(0xFFE6F4FF), mane = listOf(Color(0xFFFF8A9A), Color(0xFFFFE27A), Color(0xFF8EE08A), Color(0xFF8FD3FF)), horn = Color(0xFFFF8FC7), hat = "tiara"), UnicornPose(time = 3f, blink = 1f), Offset.Zero, size.width) }
            }
            Row {
                Canvas(Modifier.size(200.dp)) { drawUnicorn(UnicornLook(stage = 1, body = Color(0xFFD9C8FF), hat = "flowers", neck = "bell"), UnicornPose(time = 4f, sleeping = true), Offset.Zero, size.width) }
                Canvas(Modifier.size(200.dp)) { drawUnicorn(UnicornLook(stage = 2, hat = "party", glasses = "star", saddle = "star"), UnicornPose(time = 5f, eating = 1f, hop = 20f, squash = 0.5f), Offset.Zero, size.width) }
            }
        }
    }

    @Test fun homes() = rule.shot("homes") {
        Column {
            Row {
                Canvas(Modifier.size(200.dp, 420.dp)) { drawHome(Area.MEADOW, false, 3f) }
                Canvas(Modifier.size(200.dp, 420.dp)) { drawHome(Area.MEADOW, true, 3f) }
            }
            Row {
                Canvas(Modifier.size(200.dp, 420.dp)) { drawHome(Area.CRYSTAL, false, 3f) }
                Canvas(Modifier.size(200.dp, 420.dp)) { drawHome(Area.BEACH, false, 3f) }
            }
        }
    }
}
