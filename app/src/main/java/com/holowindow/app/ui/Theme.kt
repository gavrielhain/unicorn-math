package com.holowindow.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

object HoloColors {
    val Cyan = Color(0xFF00E5FF)
    val Magenta = Color(0xFFFF40D8)
    val Violet = Color(0xFF7B2BFF)
    val Yellow = Color(0xFFFFE14D)
    val Bg = Color(0xFF05060F)
    val Panel = Color(0xE610121F)
    val PanelLight = Color(0x3310121F)
    val Text = Color(0xFFEFF3FF)
    val TextDim = Color(0xFFA9B0C8)
    val Green = Color(0xFF3DFF8F)
}

/** Dark Material 3 theme with the UI forced to right-to-left for Hebrew. */
@Composable
fun HoloUiTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = HoloColors.Cyan,
        onPrimary = Color(0xFF00151A),
        secondary = HoloColors.Magenta,
        tertiary = HoloColors.Yellow,
        background = HoloColors.Bg,
        surface = Color(0xFF10121F),
        surfaceContainerLow = Color(0xFF10121F),
        onSurface = HoloColors.Text,
        onBackground = HoloColors.Text,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
