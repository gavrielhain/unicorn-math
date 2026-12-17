package com.unicornmath.app.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.unicornmath.app.UpdateUi
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.UnicornProfile
import com.unicornmath.app.ui.HatchScreen
import com.unicornmath.app.ui.HubScreen
import com.unicornmath.app.ui.UpdateDialog
import com.unicornmath.app.update.Release
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class HubShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = "2026-12-17"
    private val base = GameState(
        profile = UnicornProfile("נוצה", hatched = true), stars = 42, totalStars = 150, celebratedStage = 1, streakDays = 3,
        owned = setOf("decor_flowers", "decor_lanterns", "decor_fountain", "decor_mushroom", "hat_crown"),
        equipped = mapOf("hat" to "hat_crown"),
        days = listOf(com.unicornmath.app.game.DayStat(today, solved = 6)),
    )

    @Test fun hubDay() = rule.shot("hub_day", 1500) {
        HubScreen(base, 11, today, {}, {}, {}, {}, {}, {})
    }

    @Test fun hubNight() = rule.shot("hub_night", 1500) {
        HubScreen(base.copy(owned = base.owned + "decor_tree" + "decor_bed" + "decor_table" + "decor_swing", days = listOf(com.unicornmath.app.game.DayStat(today, solved = 12))), 21, today, {}, {}, {}, {}, {}, {})
    }

    @Test fun hatchEgg() = rule.shot("hatch_egg", 800) { HatchScreen(onDone = {}) }

    @Test fun hatchChoose() = rule.shot("hatch_choose", 800) { HatchScreen(onDone = {}, startHatched = true) }

    @Test fun updateDialog() = rule.shot("update_dialog", 500) {
        Box(Modifier.fillMaxSize()) {
            HubScreen(base, 11, today, {}, {}, {}, {}, {}, {})
            UpdateDialog(UpdateUi.Available(Release(12, "", "", 0)), {}, {}, {}, inline = true)
        }
    }

    @Test fun updatePermission() = rule.shot("update_permission", 500) {
        UpdateDialog(UpdateUi.NeedPermission(java.io.File("x")), {}, {}, {}, inline = true)
    }
}
