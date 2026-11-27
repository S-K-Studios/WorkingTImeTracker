package com.worktracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Subtle haptics for key actions, in one place so the strength is easy to tune.
 * [tick] for selections and toggles, [confirm] for primary actions (logging a shift, saving),
 * [warn] for destructive actions. All best-effort: a device without a vibrator simply ignores them.
 */
class Haptics(private val feedback: HapticFeedback) {
    fun tick() = safely { feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    fun confirm() = safely { feedback.performHapticFeedback(HapticFeedbackType.LongPress) }
    fun warn() = safely { feedback.performHapticFeedback(HapticFeedbackType.LongPress) }
    private inline fun safely(block: () -> Unit) { try { block() } catch (_: Throwable) {} }
}

@Composable
fun rememberHaptics(): Haptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { Haptics(feedback) }
}
