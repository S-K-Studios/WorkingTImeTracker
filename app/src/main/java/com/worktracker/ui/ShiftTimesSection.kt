package com.worktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.worktracker.domain.ShiftTimes
import com.worktracker.ui.theme.CardShape
import com.worktracker.ui.theme.LocalIos
import com.worktracker.ui.theme.MinTouch
import com.worktracker.util.Format

/**
 * Collapsible "Start, finish & breaks" section of the Edit Day screen. State lives in the caller
 * (so Save can persist it); times are minutes after midnight, [ShiftTimes.UNSET] when not recorded.
 */
@Composable
fun ShiftTimesSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    startMinute: Int,
    finishMinute: Int,
    onStart: (Int) -> Unit,
    onFinish: (Int) -> Unit,
    onClearTimes: () -> Unit,
    breakText: String,
    onBreakText: (String) -> Unit,
    netHours: Double?
) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    var pickStart by remember { mutableStateOf(false) }
    var pickFinish by remember { mutableStateOf(false) }
    val breakMinutes = breakText.trim().toIntOrNull() ?: 0
    val hasTimes = ShiftTimes.isValid(startMinute) && ShiftTimes.isValid(finishMinute)
    val overnight = hasTimes && ShiftTimes.isOvernight(startMinute, finishMinute)
    val summary = when {
        hasTimes -> "${ShiftTimes.format(startMinute)} – ${ShiftTimes.format(finishMinute)}" +
            (if (overnight) " (+1 day)" else "") +
            (if (breakMinutes > 0) " · ${breakMinutes}m break" else "")
        breakMinutes > 0 -> "${breakMinutes}m unpaid break"
        else -> "Optional — add times and a break"
    }

    SectionBox {
        CollapsibleHeader("Start, finish & breaks", expanded, subtitle = summary, onToggle = onToggle)
        AnimatedSection(expanded) {
            InsetGroup(
                modifier = Modifier.padding(top = 2.dp),
                rows = listOf(
                    { TimeRow("Start time", startMinute) { pickStart = true } },
                    { TimeRow("Finish time", finishMinute) { pickFinish = true } }
                )
            )
            if (overnight) SectionFooter("Overnight: finishes the next day (+1 day).")
            if (ShiftTimes.isValid(startMinute) || ShiftTimes.isValid(finishMinute)) {
                Text(
                    "Clear times", style = MaterialTheme.typography.bodyMedium, color = ios.blue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.heightIn(min = MinTouch).clickable { haptics.tick(); onClearTimes() }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }

            SectionHeader("Unpaid break")
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShiftTimes.BREAK_CHIPS.forEach { m ->
                    val selected = breakMinutes == m
                    BreakChip("${m}m", selected, Modifier.weight(1f)) { haptics.tick(); onBreakText(m.toString()) }
                }
            }
            InsetGroup(
                modifier = Modifier.padding(top = 8.dp),
                rows = listOf({
                    FieldRow("Custom break (minutes)", breakText,
                        { onBreakText(it.filter { c -> c.isDigit() }.take(4)) }, KeyboardType.Number)
                })
            )

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Net worked hours", style = MaterialTheme.typography.bodyLarge, color = ios.label,
                    modifier = Modifier.weight(1f))
                Text(if (netHours == null) "—" else Format.hours(netHours),
                    style = MaterialTheme.typography.titleLarge, color = ios.blue)
            }
        }
    }

    if (pickStart) TimeDialog("Start time", startMinute, { pickStart = false }) { onStart(it); pickStart = false }
    if (pickFinish) TimeDialog("Finish time", finishMinute, { pickFinish = false }) { onFinish(it); pickFinish = false }
}

@Composable
private fun TimeRow(label: String, minute: Int, onClick: () -> Unit) {
    val ios = LocalIos.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinTouch).clickable(onClick = onClick)
            .semantics { contentDescription = "$label, ${ShiftTimes.format(minute)}" }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ios.label, modifier = Modifier.weight(1f))
        Text(ShiftTimes.format(minute), style = MaterialTheme.typography.titleMedium,
            color = if (ShiftTimes.isValid(minute)) ios.blue else ios.secondaryLabel)
    }
}

@Composable
private fun BreakChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ios = LocalIos.current
    Box(
        modifier.heightIn(min = MinTouch).clip(CardShape)
            .background(if (selected) ios.blue else ios.card)
            .border(1.dp, if (selected) ios.blue else ios.outline, CardShape)
            .clickable(onClick = onClick)
            .semantics { role = Role.RadioButton; this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge,
            color = if (selected) ios.onAccent else ios.label, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val start = if (ShiftTimes.isValid(initial)) initial else 9 * 60
    val state = rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(ShiftTimes.minuteOf(state.hour, state.minute)) }) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
