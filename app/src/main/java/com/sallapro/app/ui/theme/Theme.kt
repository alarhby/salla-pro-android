package com.sallapro.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Stitch-inspired Mint-Emerald & Warm-White Luxury Palette
val EmeraldPrimary = Color(0xFF0D9488)
val EmeraldDeep = Color(0xFF0F766E)
val EmeraldSoftContainer = Color(0xFFD9F5EE)
val OnEmeraldContainer = Color(0xFF042F2E)
val WarmAmber = Color(0xFFD97706)
val AmberContainer = Color(0xFFFEF3C7)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoftContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = Color(0xFF451A03),
    background = Color(0xFFF4FAF8),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEAF4F1),
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = Color(0xFFDCEBE6),
    error = Color(0xFFDC2626)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF451A03),
    background = Color(0xFF091017),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF111C26),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF192836),
    onSurfaceVariant = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF243647),
    error = Color(0xFFF87171)
)

@Composable
fun SallaProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}
