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

@Composable
fun DeleteDataScreen(vm: AppViewModel, onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val matches = text.trim() == CONFIRM_PHRASE

    IosScreen(title = "Delete all data") {
        SectionFooter(
            "This permanently deletes ALL jobs, every recorded day, and resets all settings. " +
                "It cannot be undone. Back up first if you might want your data later."
        )
        Spacer(Modifier.height(8.dp))
        InsetGroup(
            header = "Type “$CONFIRM_PHRASE” to confirm",
            rows = listOf { FieldRow("Confirmation", text, onValueChange = { text = it }) }
        )
        Spacer(Modifier.height(20.dp))
        ContentPadding {
            DangerButton("Delete all data", enabled = matches, onClick = {
                vm.clearAllData()
                onDone()
            })
        }
        Spacer(Modifier.height(10.dp))
        ContentPadding { PlainButton("Cancel", onClick = onDone) }
    }
}
