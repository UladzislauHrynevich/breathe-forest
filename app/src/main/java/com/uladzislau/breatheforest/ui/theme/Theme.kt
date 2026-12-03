package com.uladzislau.breatheforest.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.uladzislau.breatheforest.R

/** Rounded Nunito for numbers and headings; body text uses the system font. Variable font: one file, all weights. */
@OptIn(ExperimentalTextApi::class)
val RoundFont = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map {
        Font(R.font.nunito, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

/** Pixel font only for the big savings number. */
val PixelFont = FontFamily(Font(R.font.pixelify_sans))

// Day forest: warm parchment, soft greens, wood browns.
private val DayForest = lightColorScheme(
    primary = Color(0xFF4E7A3A),
    onPrimary = Color(0xFFFFF8E7),
    primaryContainer = Color(0xFFC9DFA8),
    onPrimaryContainer = Color(0xFF1F3315),
    secondary = Color(0xFF9C6B3C),
    onSecondary = Color(0xFFFFF8E7),
    background = Color(0xFFE9F0D9),
    onBackground = Color(0xFF2E3B26),
    surface = Color(0xFFFFF8E7),
    onSurface = Color(0xFF2E3B26),
    surfaceVariant = Color(0xFFEDE3C8),
    onSurfaceVariant = Color(0xFF5A5340),
    outline = Color(0xFF8C7A5B),
    outlineVariant = Color(0xFFD9CDB0),
    error = Color(0xFFA8553A),
)

// Night forest: deep navy sky, muted greens.
private val NightForest = darkColorScheme(
    primary = Color(0xFF8DBF73),
    onPrimary = Color(0xFF14210E),
    primaryContainer = Color(0xFF2F4A27),
    onPrimaryContainer = Color(0xFFD4E8C2),
    secondary = Color(0xFFD4A373),
    onSecondary = Color(0xFF2B1D0E),
    background = Color(0xFF131A2C),
    onBackground = Color(0xFFE3E0D2),
    surface = Color(0xFF1E2840),
    onSurface = Color(0xFFE3E0D2),
    surfaceVariant = Color(0xFF2A3550),
    onSurfaceVariant = Color(0xFFB8B4A4),
    outline = Color(0xFF5A6785),
    outlineVariant = Color(0xFF3A4566),
    error = Color(0xFFD9967A),
)

private val base = Typography()
private fun TextStyle.round(weight: FontWeight = FontWeight.Bold) = copy(fontFamily = RoundFont, fontWeight = weight)
private val AppTypography = base.copy(
    displayLarge = base.displayLarge.round(),
    displayMedium = base.displayMedium.round(),
    displaySmall = base.displaySmall.round(),
    headlineLarge = base.headlineLarge.round(),
    headlineMedium = base.headlineMedium.round(),
    headlineSmall = base.headlineSmall.round(),
    titleLarge = base.titleLarge.round(),
    titleMedium = base.titleMedium.round(FontWeight.SemiBold),
)

/** Big numbers (money, timer). Tabular digits so the number does not wobble while it ticks. */
val BigNumber = TextStyle(fontFamily = RoundFont, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, fontFeatureSettings = "tnum")

@Composable
fun BreatheTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) NightForest else DayForest, typography = AppTypography, content = content)
}
