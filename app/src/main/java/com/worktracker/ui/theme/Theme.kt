package com.worktracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** iOS-style semantic palette, provided via [LocalIos]. */
data class IosPalette(
    val blue: Color,
    val green: Color,
    val red: Color,
    val orange: Color,
    val purple: Color,
    val groupedBackground: Color,
    val card: Color,
    val field: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color
)

private val LightIos = IosPalette(
    blue = Color(0xFF007AFF),
    green = Color(0xFF34C759),
    red = Color(0xFFFF3B30),
    orange = Color(0xFFFF9500),
    purple = Color(0xFF5856D6),
    groupedBackground = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    field = Color(0xFFE9E9EF),
    label = Color(0xFF000000),
    secondaryLabel = Color(0xFF8A8A8E),
    tertiaryLabel = Color(0xFFB0B0B5),
    separator = Color(0xFFD1D1D6)
)

private val DarkIos = IosPalette(
    blue = Color(0xFF0A84FF),
    green = Color(0xFF30D158),
    red = Color(0xFFFF453A),
    orange = Color(0xFFFF9F0A),
    purple = Color(0xFF5E5CE6),
    groupedBackground = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    field = Color(0xFF2C2C2E),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0xFF98989F),
    tertiaryLabel = Color(0xFF636366),
    separator = Color(0xFF38383A)
)

val LocalIos = staticCompositionLocalOf { LightIos }

private fun materialColors(ios: IosPalette, dark: Boolean) = if (dark) darkColorScheme(
    primary = ios.blue, onPrimary = Color.White,
    secondary = ios.green, tertiary = ios.orange,
    background = ios.groupedBackground, onBackground = ios.label,
    surface = ios.card, onSurface = ios.label,
    surfaceVariant = ios.field, onSurfaceVariant = ios.secondaryLabel,
    outline = ios.separator, outlineVariant = ios.separator,
    error = ios.red, onError = Color.White
) else lightColorScheme(
    primary = ios.blue, onPrimary = Color.White,
    secondary = ios.green, tertiary = ios.orange,
    background = ios.groupedBackground, onBackground = ios.label,
    surface = ios.card, onSurface = ios.label,
    surfaceVariant = ios.field, onSurfaceVariant = ios.secondaryLabel,
    outline = ios.separator, outlineVariant = ios.separator,
    error = ios.red, onError = Color.White
)

// SF-inspired type scale (uses the platform default font).
private val IosType = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
)

private val IosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun WorkTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val ios = if (darkTheme) DarkIos else LightIos
    CompositionLocalProvider(LocalIos provides ios) {
        MaterialTheme(
            colorScheme = materialColors(ios, darkTheme),
            typography = IosType,
            shapes = IosShapes,
            content = content
        )
    }
}
