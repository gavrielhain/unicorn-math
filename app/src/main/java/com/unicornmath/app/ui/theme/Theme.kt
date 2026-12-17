package com.unicornmath.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.unicornmath.app.R

/** Bright pastel palette used across the game. */
object Magic {
    val Pink = Color(0xFFFF8FC7)
    val HotPink = Color(0xFFFF5FA8)
    val Lavender = Color(0xFFB79CFF)
    val Purple = Color(0xFF8A63F0)
    val Mint = Color(0xFF7FE3C4)
    val Sky = Color(0xFF8FD3FF)
    val SkyTop = Color(0xFFB9E2FF)
    val Lemon = Color(0xFFFFE27A)
    val Gold = Color(0xFFFFC83D)
    val Peach = Color(0xFFFFB48F)
    val Grass = Color(0xFF8EE08A)
    val GrassDark = Color(0xFF5CC46A)
    val Ink = Color(0xFF4B2A7B)
    val InkSoft = Color(0xFF7A5FA6)
    val Card = Color(0xFFFFFBFF)
    val Cream = Color(0xFFFFF4E6)
}

/** Rounded, friendly Hebrew body font (Varela Round, OFL). */
val BodyFont = FontFamily(Font(R.font.varela_round, FontWeight.Normal))

/** Bubbly display font for titles and big numbers (Fredoka, OFL). */
val DisplayFont = FontFamily(
    Font(R.font.fredoka_500, FontWeight.Medium),
    Font(R.font.fredoka_600, FontWeight.SemiBold),
    Font(R.font.fredoka_700, FontWeight.Bold),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 44.sp),
    displayMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 36.sp),
    headlineLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 30.sp),
    headlineMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 26.sp),
    titleLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    bodyLarge = TextStyle(fontFamily = BodyFont, fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = BodyFont, fontSize = 16.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = BodyFont, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
)

private val Colors = lightColorScheme(
    primary = Magic.Purple,
    onPrimary = Color.White,
    secondary = Magic.Pink,
    tertiary = Magic.Mint,
    background = Magic.SkyTop,
    surface = Magic.Card,
    onSurface = Magic.Ink,
    onBackground = Magic.Ink,
)

/** App theme. The whole UI is Hebrew, so the layout direction is always right-to-left. */
@Composable
fun UnicornTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = AppTypography) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
