package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val CONFIRM_PHRASE = "Delete Data"

/** Case-insensitive: the section header shows the phrase in capitals, so people type it that way. */
internal fun confirmationMatches(input: String) = input.trim().equals(CONFIRM_PHRASE, ignoreCase = true)

@Composable
fun DeleteDataScreen(vm: AppViewModel, onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val matches = confirmationMatches(text)

    IosScreen(title = "Delete all data") {
        SectionFooter(
            "This permanently deletes ALL jobs, every recorded day and shift, allowances, pay and payslip " +
                "settings, reminders and your setup, then takes you back to the welcome screen. " +
                "It cannot be undone — back up first if you might want this data later."
        )
        Spacer(Modifier.height(8.dp))
        InsetGroup(
            header = "Type “$CONFIRM_PHRASE” to confirm",
            rows = listOf { FieldRow("Confirmation", text, onValueChange = { text = it }) }
        )
        Spacer(Modifier.height(20.dp))
        ContentPadding {
            DangerButton(if (busy) "Deleting…" else "Delete all data", enabled = matches && !busy, onClick = {
                busy = true
                vm.deleteAllData() // runs in the ViewModel scope: survives this screen leaving composition
            })
        }
        Spacer(Modifier.height(10.dp))
        ContentPadding { PlainButton("Cancel", onClick = onDone) }
    }
}
