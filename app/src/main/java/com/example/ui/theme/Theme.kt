package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
private val TvDarkColorScheme = darkColorScheme(
    primary = CyanGlow,
    onPrimary = MidnightBg,
    primaryContainer = ElevatedCardSurface,
    onPrimaryContainer = CyanSoft,
    secondary = GoldAccent,
    onSecondary = MidnightBg,
    secondaryContainer = DeepNavySurface,
    onSecondaryContainer = TextPrimary,
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = DeepNavySurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCardSurface,
    onSurfaceVariant = TextSecondary,
    error = LiveCrimson,
    onError = TextPrimary,
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ArabicTvTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TvDarkColorScheme,
        typography = TvTypography,
        content = content,
    )
}
