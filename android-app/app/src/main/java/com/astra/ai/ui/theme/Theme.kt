package com.astra.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DeepNavyBackground = Color(0xFF060A13)
val MidnightSurface = Color(0xFF0D1424)
val ElevatedCardNavy = Color(0xFF131C31)
val IndigoPurpleAccent = Color(0xFF6E6BF2)
val SoftVioletAccent = Color(0xFF8B7FF9)
val TextPrimaryWhite = Color(0xFFF1F5F9)
val TextMutedSlate = Color(0xFF94A3B8)

private val AstraDarkColorScheme = darkColorScheme(
    primary = IndigoPurpleAccent,
    secondary = SoftVioletAccent,
    background = DeepNavyBackground,
    surface = MidnightSurface,
    surfaceVariant = ElevatedCardNavy,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = TextPrimaryWhite,
    onSurface = TextPrimaryWhite,
    onSurfaceVariant = TextMutedSlate
)

@Composable
fun AstraAITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AstraDarkColorScheme,
        content = content
    )
}

// ---- Merged from features bundle: cyan/violet palette (Color.kt). Optional; app uses AstraAITheme. ----

private val AstraDarkColors = darkColorScheme(
    primary = AstraCyan,
    onPrimary = Color(0xFF062028),
    primaryContainer = Color(0xFF163A4A),
    onPrimaryContainer = AstraTextPrimary,
    secondary = AstraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF271F4A),
    onSecondaryContainer = AstraTextPrimary,
    background = AstraObsidian,
    onBackground = AstraTextPrimary,
    surface = AstraSurface,
    onSurface = AstraTextPrimary,
    surfaceVariant = AstraSurfaceVariant,
    onSurfaceVariant = AstraTextMuted,
    outline = AstraOutline,
    error = AstraError
)

private val AstraLightColors = lightColorScheme(
    primary = Color(0xFF0891B2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    background = AstraLightBg,
    onBackground = Color(0xFF0F172A),
    surface = AstraLightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = AstraLightVariant,
    onSurfaceVariant = Color(0xFF475569)
)

@Composable
fun AstraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) AstraDarkColors else AstraLightColors,
        content = content
    )
}
