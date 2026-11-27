package com.worktracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tabular numerals: digits share one width so hours, rates, tax and pay columns line up. */
private const val TABULAR = "tnum"

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = TABULAR)

internal val AppTypography = Typography(
    displaySmall = style(32, 40, FontWeight.Bold),
    headlineMedium = style(26, 32, FontWeight.Bold),
    titleLarge = style(22, 28, FontWeight.Bold),
    titleMedium = style(17, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 22, FontWeight.Normal),
    bodyMedium = style(15, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(16, 22, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.Medium)
)

/** Large figures (hero card, take-home) — still tabular. */
val FigureStyle = style(30, 36, FontWeight.Bold)

internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** One corner radius for every card, panel, button and banner. */
val CardCorner = 16.dp
val CardShape = RoundedCornerShape(CardCorner)

/** Minimum touch-target size for anything tappable. */
val MinTouch = 48.dp
