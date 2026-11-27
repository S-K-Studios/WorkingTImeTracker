package com.worktracker.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Semantic palette (slate surfaces + teal-emerald accent), provided via [LocalIos].
 * The class keeps its original field names so every screen keeps compiling: [blue] is the
 * brand accent (teal-emerald), not blue. Text/accent pairs meet WCAG AA (>= 4.5:1) in both
 * themes; [onAccent] is the text colour to use on top of [blue] and [red] fills.
 */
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
    val separator: Color,
    /** Section-container border: >= 3:1 against both the page and the card fill. */
    val outline: Color,
    val onAccent: Color
)

internal val LightIos = IosPalette(
    blue = Color(0xFF0B7A63),
    green = Color(0xFF1E7B45),
    red = Color(0xFFC62828),
    orange = Color(0xFFA85A00),
    purple = Color(0xFF5B4BB5),
    groupedBackground = Color(0xFFF3F6F8),
    card = Color(0xFFFFFFFF),
    field = Color(0xFFE8EEF1),
    label = Color(0xFF0F1B24),
    secondaryLabel = Color(0xFF4A5B67),
    tertiaryLabel = Color(0xFF5F6E79),
    separator = Color(0xFFDCE3E8),
    outline = Color(0xFF7C8C98),
    onAccent = Color(0xFFFFFFFF)
)

internal val DarkIos = IosPalette(
    blue = Color(0xFF3DD6A5),
    green = Color(0xFF5BD08A),
    red = Color(0xFFFF8A80),
    orange = Color(0xFFFFB74D),
    purple = Color(0xFFB3A8FF),
    groupedBackground = Color(0xFF0B1216),
    card = Color(0xFF15212A),
    field = Color(0xFF202F38),
    label = Color(0xFFEAF1F4),
    secondaryLabel = Color(0xFFA9B8C1),
    tertiaryLabel = Color(0xFF8394A0),
    separator = Color(0xFF273640),
    outline = Color(0xFF5F7482),
    onAccent = Color(0xFF06231B)
)
