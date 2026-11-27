package com.worktracker.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.worktracker.diag.CrashLogger
import java.io.File

/** Copy the report to the clipboard. Never throws. */
fun copyCrashReport(context: Context) {
    try {
        val text = CrashLogger.get()?.report() ?: "Crash logger unavailable."
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("WorkTimeTracker crash report", text))
        Toast.makeText(context, "Crash report copied", Toast.LENGTH_SHORT).show()
    } catch (_: Throwable) {
        Toast.makeText(context, "Could not copy report", Toast.LENGTH_SHORT).show()
    }
}

/** Share the log file through the system share sheet. Never throws. */
fun exportCrashLog(context: Context) {
    try {
        val logger = CrashLogger.get() ?: return
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "WorkTimeTracker-crash-log.txt").also { it.writeText(logger.report()) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export crash log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (t: Throwable) {
        Toast.makeText(context, "Could not export log", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun CrashLogDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val text = remember { CrashLogger.get()?.report() ?: "Crash logger unavailable." }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Crash log") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { copyCrashReport(context) }) { Text("Copy") }
                TextButton(onClick = { exportCrashLog(context) }) { Text("Export") }
                TextButton(onClick = onClose) { Text("Close") }
            }
        }
    )
}

/**
 * Non-blocking "previous session crashed" banner. Shows only if the last run recorded an uncaught
 * crash and the user hasn't dismissed it. Sits at the top of the setup / entry screen.
 */
@Composable
fun CrashRecoveryBanner(modifier: Modifier = Modifier) {
    val ios = com.worktracker.ui.theme.LocalIos.current
    val context = LocalContext.current
    var visible by remember { mutableStateOf(CrashLogger.get()?.hasUnseenCrash() == true) }
    var viewing by remember { mutableStateOf(false) }
    if (!visible) return

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ios.orange.copy(alpha = 0.16f))
            .padding(12.dp)
    ) {
        Text("Previous session crashed — View / Copy Crash Log",
            style = MaterialTheme.typography.bodyMedium, color = ios.label, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { viewing = true }) { Text("View") }
            TextButton(onClick = { copyCrashReport(context) }) { Text("Copy") }
            TextButton(onClick = { exportCrashLog(context) }) { Text("Export") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { CrashLogger.get()?.markSeen(); visible = false }) { Text("Dismiss") }
        }
    }
    if (viewing) CrashLogDialog(onClose = { viewing = false; CrashLogger.get()?.markSeen() })
}

/** Settings > Diagnostics & Issue Logs. */
@Composable
fun DiagnosticsSection() {
    val ios = com.worktracker.ui.theme.LocalIos.current
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var viewing by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val logger = CrashLogger.get()
    val count = remember(tick) { logger?.readEntries()?.size ?: 0 }
    val kb = remember(tick) { ((logger?.sizeBytes() ?: 0L) + 512) / 1024 }

    SectionHeader("Diagnostics & Issue Logs")
    SectionFooter(SettingsOutlines.diagnostics(count, kb))
    InsetGroup(
        footer = "Stored only on this device (max 200 KB, oldest entries dropped). Nothing is ever sent anywhere. " +
            "Entries hold app version, device/OS, screen and stack trace — never your notes or pay details.",
        rows = listOf(
            { ValueRow("Logged entries", "$count · $kb KB") },
            { NavRow("View log", subtitle = SettingsOutlines.DIAG_VIEW, titleColor = ios.blue, showChevron = false) { viewing = true } },
            { NavRow("Copy Crash Report", subtitle = SettingsOutlines.DIAG_COPY, titleColor = ios.blue, showChevron = false) { copyCrashReport(context) } },
            { NavRow("Export Log File", subtitle = SettingsOutlines.DIAG_EXPORT, titleColor = ios.blue, showChevron = false) { exportCrashLog(context) } },
            { NavRow("Clear Logs", subtitle = SettingsOutlines.DIAG_CLEAR, titleColor = ios.red, showChevron = false) { confirmClear = true } }
        )
    )
    if (viewing) CrashLogDialog(onClose = { viewing = false })
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear logs?") },
            text = { Text("This deletes all stored crash and error entries on this device.") },
            confirmButton = { TextButton(onClick = { logger?.clear(); tick++; confirmClear = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}
