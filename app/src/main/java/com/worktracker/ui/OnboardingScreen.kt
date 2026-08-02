package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Format
import java.time.LocalDate

@Composable
fun OnboardingScreen(vm: AppViewModel, onDone: () -> Unit) {
    val ios = LocalIos.current
    val context = LocalContext.current
    var rate by remember { mutableStateOf("12.21") }
    var start by remember { mutableStateOf(0L) }

    fun openPicker() {
        val base = if (start > 0L) LocalDate.ofEpochDay(start) else LocalDate.now()
        android.app.DatePickerDialog(
            context,
            { _, y, m, d -> start = LocalDate.of(y, m + 1, d).toEpochDay() },
            base.year, base.monthValue - 1, base.dayOfMonth
        ).show()
    }

    IosScreen(title = "Welcome") {
        Text(
            "WorkTimeTracker records your hours and estimates your UK take-home pay — fully offline, " +
                "no ads, no account. Everything below is editable later in Settings.",
            style = MaterialTheme.typography.bodyLarge, color = ios.secondaryLabel,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Spacer(Modifier.height(10.dp))

        InsetGroup(
            header = "Your pay",
            footer = "You can set your tax code, pension and more in Settings.",
            rows = listOf {
                FieldRow("Hourly rate (£)", rate, onValueChange = { rate = it.filter { c -> c.isDigit() || c == '.' } }, KeyboardType.Decimal)
            }
        )

        InsetGroup(
            header = "Start date (optional)",
            footer = "Days before your start date won't be pre-filled, so past months stay empty.",
            rows = listOf {
                NavRow("Work start date", value = if (start > 0L) Format.day(start) else "Not set", onClick = ::openPicker)
            }
        )

        SectionHeader("Schedule")
        SectionFooter("Default is Mon–Fri 7.5h per day. Change it any time in Settings → Weekly schedule.")

        Spacer(Modifier.height(24.dp))
        ContentPadding {
            PrimaryButton("Get started", onClick = {
                vm.completeOnboarding(rate.toDoubleOrNull(), start)
                onDone()
            })
        }
    }
}
