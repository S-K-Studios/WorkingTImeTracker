package com.worktracker.ui

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import com.worktracker.ui.theme.AppTypography
import com.worktracker.ui.theme.CardCorner
import com.worktracker.ui.theme.DarkIos
import com.worktracker.ui.theme.FigureStyle
import com.worktracker.ui.theme.LightIos
import com.worktracker.ui.theme.MinTouch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignSystemTest {
    @Test
    fun cardsUseOneSixteenDpCornerAndTouchTargetsAre48dp() {
        assertEquals(16.dp, CardCorner)
        assertEquals(48.dp, MinTouch)
    }

    @Test
    fun everyTextStyleUsesTabularNumerals() {
        listOf(
            AppTypography.displaySmall, AppTypography.headlineMedium, AppTypography.titleLarge, AppTypography.titleMedium,
            AppTypography.bodyLarge, AppTypography.bodyMedium, AppTypography.bodySmall,
            AppTypography.labelLarge, AppTypography.labelMedium, FigureStyle
        ).forEach { assertEquals("tnum", it.fontFeatureSettings) }
    }

    private fun luminance(c: androidx.compose.ui.graphics.Color): Double {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92 else Math.pow(((v + 0.055) / 1.055), 2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }
    private fun contrast(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
        val l1 = luminance(a); val l2 = luminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test
    fun primaryAndSecondaryTextStayReadableOnCardsInBothThemes() {
        listOf(LightIos, DarkIos).forEach { p ->
            assertTrue("label on card", contrast(p.label, p.card) >= 7.0)
            assertTrue("secondary on card", contrast(p.secondaryLabel, p.card) >= 4.5)
            assertTrue("secondary on background", contrast(p.secondaryLabel, p.groupedBackground) >= 4.5)
            assertTrue("accent text on card", contrast(p.blue, p.card) >= 4.5)
            assertTrue("on-accent on accent", contrast(p.onAccent, p.blue) >= 4.5)
            assertNotEquals("card stands off the background", p.card, p.groupedBackground)
            assertNotEquals("hairline differs from card", p.separator, p.card)
        }
    }

    private class RecordingFeedback(val fail: Boolean = false) : HapticFeedback {
        val types = mutableListOf<HapticFeedbackType>()
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            if (fail) error("no vibrator")
            types += hapticFeedbackType
        }
    }

    @Test
    fun hapticsFireOnTickConfirmAndWarn() {
        val f = RecordingFeedback()
        val h = Haptics(f)
        h.tick(); h.confirm(); h.warn()
        assertEquals(3, f.types.size)
        assertEquals(HapticFeedbackType.TextHandleMove, f.types[0])
    }

    @Test
    fun hapticsNeverThrowEvenWithoutAVibrator() {
        val h = Haptics(RecordingFeedback(fail = true))
        h.tick(); h.confirm(); h.warn()
    }

    @Test
    fun sectionOutlineIsClearlyVisibleAgainstPageAndCardInBothThemes() {
        for (p in listOf(LightIos, DarkIos)) {
            assertTrue("outline on page", contrast(p.outline, p.groupedBackground) >= 3.0)
            assertTrue("outline on card", contrast(p.outline, p.card) >= 3.0)
        }
    }
}
