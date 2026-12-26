package com.stride.steptracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.stride.steptracker.R

/** Colours sampled from the launcher icon: navy ground, lime to green to cyan sweep. */
object Brand {
    val Navy = Color(0xFF061440)
    val Lime = Color(0xFFC6F432)
    val Green = Color(0xFF2CEB5A)
    val Cyan = Color(0xFF0CE8F0)
    val OnNavy = Color.White
    val OnNavyMuted = Color(0xFFAAB8E0)
}

private val Light = lightColorScheme(
    primary = Color(0xFF00707C),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFCDEFF2),
    onSecondaryContainer = Brand.Navy,
    background = Color(0xFFF3F6FC),
    onBackground = Color(0xFF0B1638),
    surface = Color(0xFFF3F6FC),
    onSurface = Color(0xFF0B1638),
    surfaceVariant = Color(0xFFD5DEEF),
    onSurfaceVariant = Color(0xFF535F82),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFDFE6F3),
    outline = Color(0xFF7A86A8),
    outlineVariant = Color(0xFFD9E0EE),
    error = Color(0xFFB3261E)
)

private val Dark = darkColorScheme(
    primary = Brand.Cyan,
    onPrimary = Brand.Navy,
    secondaryContainer = Color(0xFF173A66),
    onSecondaryContainer = Color(0xFFE6EDFF),
    background = Color(0xFF030A22),
    onBackground = Color(0xFFE6EDFF),
    surface = Color(0xFF030A22),
    onSurface = Color(0xFFE6EDFF),
    surfaceVariant = Color(0xFF203364),
    onSurfaceVariant = Brand.OnNavyMuted,
    surfaceContainer = Brand.Navy,
    surfaceContainerHigh = Color(0xFF0B1C50),
    surfaceContainerHighest = Color(0xFF1A2B5C),
    outline = Color(0xFF6B7BAC),
    outlineVariant = Color(0xFF1A2A58),
    error = Color(0xFFFFB4AB)
)

@OptIn(ExperimentalTextApi::class)
private fun overpass(weight: FontWeight) =
    Font(R.font.overpass, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Overpass = FontFamily(
    overpass(FontWeight.Normal), overpass(FontWeight.SemiBold), overpass(FontWeight.ExtraBold)
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Float = 0f) = TextStyle(
    fontFamily = Overpass, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight,
    letterSpacing = spacing.sp, fontFeatureSettings = "tnum"
)

private val Type = Typography(
    displayLarge = style(80, 80, FontWeight.ExtraBold, -3f),
    headlineLarge = style(34, 40, FontWeight.ExtraBold, -0.8f),
    headlineMedium = style(28, 34, FontWeight.ExtraBold, -0.5f),
    headlineSmall = style(24, 30, FontWeight.ExtraBold, -0.3f),
    titleLarge = style(20, 26, FontWeight.ExtraBold),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = style(11, 14, FontWeight.SemiBold)
)

@Composable
fun StrideTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
