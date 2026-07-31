package com.worktracker.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF0B6E4F)
private val GreenDark = Color(0xFF08553D)
private val Amber = Color(0xFFB26A00)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    secondary = Amber,
    onSecondary = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5CD1A6),
    onPrimary = Color(0xFF00382A),
    secondary = Color(0xFFF2B450),
    onSecondary = Color(0xFF3A2600)
)

@Composable
fun WorkTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
