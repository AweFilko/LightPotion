package com.lightpotion.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Apothecary-at-night palette. The app is a companion to a glowing object,
// so it commits to a single dark look; the glow carries the colour.
val Ink = Color(0xFF0F0C17)
val Vial = Color(0xFF1A1428) // raised surfaces
val Lavender = Color(0xFFC9A6FF) // the potion's idle glow
val Parchment = Color(0xFFEDE7F4)
val Faded = Color(0xFF9A8FB0)

// LED contract colours, used for the orb and the test buttons.
val PotionWhite = Color(0xFFF4F1E8)
val PotionGreen = Color(0xFF4ADE80)
val PotionBlue = Color(0xFF60A5FA)
val PotionYellow = Color(0xFFFACC15)

private val PotionColorScheme = darkColorScheme(
    primary = Lavender,
    onPrimary = Ink,
    background = Ink,
    onBackground = Parchment,
    surface = Vial,
    onSurface = Parchment,
    surfaceVariant = Vial,
    onSurfaceVariant = Faded,
    secondary = Faded,
    onSecondary = Ink,
    outline = Color(0xFF342A4A),
)

// Serif display over the default sans body: label on an old bottle,
// instructions in plain print.
private val PotionTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        letterSpacing = 0.5.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.8.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.6.sp,
    ),
)

@Composable
fun LightPotionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PotionColorScheme,
        typography = PotionTypography,
        content = content,
    )
}
