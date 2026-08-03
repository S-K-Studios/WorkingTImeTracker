package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val CONFIRM_PHRASE = "Delete Data"

@Composable
fun DeleteDataScreen(vm: AppViewModel, onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val matches = text.trim() == CONFIRM_PHRASE
    val showUndo = com.worktracker.LocalSnackbar.current
    val scope = rememberCoroutineScope()

    IosScreen(title = "Delete all data") {
        SectionFooter(
            "This permanently deletes ALL jobs, every recorded day, and resets all settings. " +
                "You'll get a brief chance to undo right after, but don't rely on it — back up first " +
                "if you might want this data later."
        )
        Spacer(Modifier.height(8.dp))
        InsetGroup(
            header = "Type “$CONFIRM_PHRASE” to confirm",
            rows = listOf { FieldRow("Confirmation", text, onValueChange = { text = it }) }
        )
        Spacer(Modifier.height(20.dp))
        ContentPadding {
            DangerButton("Delete all data", enabled = matches, onClick = {
                scope.launch {
                    val snapshot = vm.snapshotAll()
                    vm.clearAllData()
                    showUndo("All data deleted") { vm.restoreSnapshot(snapshot) }
                    onDone()
                }
            })
        }
        Spacer(Modifier.height(10.dp))
        ContentPadding { PlainButton("Cancel", onClick = onDone) }
    }
}
