package com.worktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.worktracker.domain.DayCell
import com.worktracker.domain.DayStatus
import com.worktracker.pay.WeeklySchedule
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Dates
import java.time.LocalDate

/** A month/week calendar grid: cells coloured by day status, tappable to edit that day. */
@Composable
fun CalendarGrid(cells: List<DayCell>, today: Long, onDay: (Long) -> Unit) {
    if (cells.isEmpty()) return
    val ios = LocalIos.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth()) {
            WeeklySchedule.DAY_LABELS.forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = ios.secondaryLabel,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(bottom = 4.dp))
            }
        }
        // Leading blanks so the first day lands in its weekday column.
        val lead = Dates.mondayIndex(cells.first().epochDay)
        val slots: List<DayCell?> = List(lead) { null } + cells
        slots.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                week.forEach { cell ->
                    if (cell == null) Box(Modifier.weight(1f)) else DayCell(cell, cell.epochDay == today, onDay)
                }
                repeat(7 - week.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(cell: DayCell, isToday: Boolean, onDay: (Long) -> Unit) {
    val ios = LocalIos.current
    val base = when (cell.status) {
        DayStatus.WORKED_CONFIRMED -> ios.green
        DayStatus.WORKED_PENDING -> ios.orange
        DayStatus.ANNUAL_LEAVE -> ios.blue
        DayStatus.SICK -> ios.red
        DayStatus.BANK_HOLIDAY -> ios.purple
        DayStatus.INDUCTION -> ios.green
        DayStatus.REST -> null
    }
    val dom = LocalDate.ofEpochDay(cell.epochDay).dayOfMonth
    Box(
        Modifier.weight(1f).padding(2.dp).aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(base?.copy(alpha = 0.22f) ?: ios.field)
            .then(if (isToday) Modifier.border(1.5.dp, ios.blue, RoundedCornerShape(8.dp)) else Modifier)
            .clickable { onDay(cell.epochDay) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            dom.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = base ?: ios.secondaryLabel,
            fontWeight = if (cell.status == DayStatus.WORKED_CONFIRMED || isToday) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** Small colour key for the calendar. */
@Composable
fun CalendarLegend() {
    val ios = LocalIos.current
    val items = listOf(
        "Worked" to ios.green, "To confirm" to ios.orange, "Leave" to ios.blue,
        "Sick" to ios.red, "Bank hol." to ios.purple
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = 0.35f))
                    .padding(5.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = ios.secondaryLabel)
            }
        }
    }
}
