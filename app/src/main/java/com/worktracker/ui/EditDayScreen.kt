package com.worktracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.util.Dates
import com.worktracker.util.Format

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDayScreen(vm: AppViewModel, epochDay: Long, onDone: () -> Unit) {
    val schedule by vm.schedule.collectAsStateWithLifecycle()
    val expected = schedule.expectedFor(Dates.mondayIndex(epochDay))

    var loaded by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(RecordType.WORKED) }
    var hoursText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var hadRecord by remember { mutableStateOf(false) }

    LaunchedEffect(epochDay) {
        val existing = vm.getDay(epochDay)
        if (existing != null) {
            hadRecord = true
            type = existing.recordType
            hoursText = Format.plain(existing.hours)
            note = existing.note
            rateText = existing.rateOverride?.let { Format.plain(it) } ?: ""
        } else {
            type = if (expected > 0.0) RecordType.WORKED else RecordType.WORKED
            hoursText = Format.plain(if (expected > 0.0) expected else 0.0)
        }
        loaded = true
    }
    if (!loaded) return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(Format.day(epochDay), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (expected > 0.0) {
            Text("Scheduled: ${Format.hours(expected)} expected", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline)
        } else {
            Text("Non-working day in your schedule", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline)
        }

        Text("Type", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(type == RecordType.WORKED, { type = RecordType.WORKED }, { Text("Worked") })
            FilterChip(type == RecordType.ANNUAL_LEAVE, { type = RecordType.ANNUAL_LEAVE }, { Text("Annual leave") })
            FilterChip(type == RecordType.SICK, { type = RecordType.SICK }, { Text("Sick") })
            FilterChip(type == RecordType.BANK_HOLIDAY, { type = RecordType.BANK_HOLIDAY }, { Text("Bank holiday") })
        }

        if (type == RecordType.WORKED || type == RecordType.ANNUAL_LEAVE || type == RecordType.BANK_HOLIDAY) {
            OutlinedTextField(
                value = hoursText,
                onValueChange = { hoursText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(if (type == RecordType.WORKED) "Hours worked" else "Paid hours") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (type == RecordType.SICK) {
            Text("Sick pay is estimated as Statutory Sick Pay (2026/27), spread across your working days.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        }
        if (type == RecordType.WORKED) {
            OutlinedTextField(
                value = rateText,
                onValueChange = { rateText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Hourly rate override (optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        OutlinedTextField(
            value = note, onValueChange = { note = it },
            label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val hours = when (type) {
                    RecordType.SICK -> expected
                    else -> hoursText.toDoubleOrNull() ?: 0.0
                }
                vm.upsert(
                    DayRecord(
                        epochDay = epochDay,
                        type = type.name,
                        hours = hours,
                        confirmed = true,
                        note = note.trim(),
                        rateOverride = if (type == RecordType.WORKED) rateText.toDoubleOrNull() else null
                    )
                )
                onDone()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }

        if (hadRecord) {
            OutlinedButton(onClick = { vm.clearDay(epochDay); onDone() }, modifier = Modifier.fillMaxWidth()) {
                Text("Clear this day")
            }
        }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}
