package com.unicornmath.app.screenshots

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.unicornmath.app.MainActivity
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class AppSmoke {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun launchesToHatch() {
        Assume.assumeTrue(System.getProperty("screenshots") == "true")
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(3000)
        rule.waitForIdle()
        rule.onNodeWithText("מצאת ביצה קסומה", substring = true).assertExists()
    }
}
