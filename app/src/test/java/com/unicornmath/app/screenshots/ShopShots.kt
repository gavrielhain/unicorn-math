package com.unicornmath.app.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.ShopCat
import com.unicornmath.app.game.UnicornProfile
import com.unicornmath.app.ui.ShopScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ShopShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val s = GameState(profile = UnicornProfile("נוצה", hatched = true), stars = 95, totalStars = 500, owned = setOf("hat_bow"), equipped = mapOf("hat" to "hat_bow"))

    @Test fun food() = rule.shot("shop_food", 800) { ShopScreen(s, {}, {}, ShopCat.FOOD) }
    @Test fun hats() = rule.shot("shop_hats", 800) { ShopScreen(s, {}, {}, ShopCat.HAT) }
    @Test fun mane() = rule.shot("shop_mane", 800) { ShopScreen(s, {}, {}, ShopCat.MANE) }
    @Test fun decor() = rule.shot("shop_decor", 800) { ShopScreen(s, {}, {}, ShopCat.DECOR) }
    @Test fun areas() = rule.shot("shop_areas", 800) { ShopScreen(s, {}, {}, ShopCat.AREA) }
}
