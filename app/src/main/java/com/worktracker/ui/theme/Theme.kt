package com.worktracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalIos = staticCompositionLocalOf { LightIos }

private fun materialColors(p: IosPalette, dark: Boolean) = if (dark) darkColorScheme(
    primary = p.blue, onPrimary = p.onAccent,
    secondary = p.green, tertiary = p.orange,
    background = p.groupedBackground, onBackground = p.label,
    surface = p.card, onSurface = p.label,
    surfaceVariant = p.field, onSurfaceVariant = p.secondaryLabel,
    outline = p.separator, outlineVariant = p.separator,
    error = p.red, onError = p.onAccent
) else lightColorScheme(
    primary = p.blue, onPrimary = p.onAccent,
    secondary = p.green, tertiary = p.orange,
    background = p.groupedBackground, onBackground = p.label,
    surface = p.card, onSurface = p.label,
    surfaceVariant = p.field, onSurfaceVariant = p.secondaryLabel,
    outline = p.separator, outlineVariant = p.separator,
    error = p.red, onError = p.onAccent
)

@Composable
fun WorkTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkIos else LightIos
    CompositionLocalProvider(LocalIos provides palette) {
        MaterialTheme(
            colorScheme = materialColors(palette, darkTheme),
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
