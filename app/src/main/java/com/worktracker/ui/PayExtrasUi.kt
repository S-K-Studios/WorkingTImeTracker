package com.worktracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.worktracker.domain.PayPeriods
import com.worktracker.domain.PayslipConfig
import com.worktracker.pay.AllowanceConfig
import com.worktracker.pay.AllowanceMode
import com.worktracker.pay.AllowanceRule
import com.worktracker.pay.CustomAllowance
import com.worktracker.pay.PayFrequency
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Dates
import com.worktracker.util.Format
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private fun cleanDecimal(s: String) = s.filter { it.isDigit() || it == '.' }

/** Large thumb-friendly selection card (≥60dp). */
@Composable
fun ChoiceCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ios = LocalIos.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(shape)
            .background(if (selected) ios.blue.copy(alpha = 0.12f) else ios.card)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ios.blue else ios.separator), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ios.label, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
        }
        if (selected) Text("✓", style = MaterialTheme.typography.titleLarge, color = ios.blue)
    }
}

/** 1–4 week pattern selector as four cards. [selected] is 1..4. */
@Composable
fun PatternCards(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        "1 Week" to "Same hours every week",
        "2 Weeks" to "Alternating fortnightly rota",
        "3 Weeks" to "Three-week repeating rota",
        "4 Weeks" to "Four-week repeating rota"
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEachIndexed { i, (t, s) -> ChoiceCard(t, s, selected == i + 1, { onSelect(i + 1) }) }
    }
}

/** Seven weekday chips; value is ISO 1 (Mon) … 7 (Sun). */
@Composable
fun WeekdayChips(selected: Int, onSelect: (Int) -> Unit) {
    val ios = LocalIos.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..7).forEach { d ->
            val sel = d == selected
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) ios.blue else ios.field)
                    .clickable { onSelect(d) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, Locale.UK).take(3),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) ios.onAccent else ios.label
                )
            }
        }
    }
}

/**
 * Pay frequency + payday + payroll cut-off. All values optional (0 = default) so setup stays quick.
 */
@Composable
fun PayslipFields(
    cfg: PayslipConfig,
    onChange: (PayslipConfig) -> Unit
) {
    val ios = LocalIos.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SegmentedControl(
            listOf("Weekly", "Monthly"),
            if (cfg.frequency == PayFrequency.WEEKLY) 0 else 1,
            Modifier.fillMaxWidth()
        ) { i ->
            val f = if (i == 0) PayFrequency.WEEKLY else PayFrequency.MONTHLY
            // Switching frequency resets to that frequency's sensible defaults.
            if (f != cfg.frequency) onChange(PayslipConfig(f, 0, 0))
        }
        if (cfg.frequency == PayFrequency.WEEKLY) {
            Text("Payroll cut-off day", style = MaterialTheme.typography.labelLarge, color = ios.secondaryLabel)
            WeekdayChips(cfg.cutOff) { onChange(cfg.copy(cutOffValue = it)) }
            Text("Payday", style = MaterialTheme.typography.labelLarge, color = ios.secondaryLabel)
            WeekdayChips(cfg.payday) { onChange(cfg.copy(paydayValue = it)) }
        } else {
            InsetGroup(rows = listOf(
                {
                    FieldRow("Payroll cut-off (day of month, 31 = month end)", cfg.cutOff.toString(), {
                        onChange(cfg.copy(cutOffValue = it.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(1, 31) ?: 0))
                    }, KeyboardType.Number)
                },
                {
                    FieldRow("Payday (day of month)", cfg.payday.toString(), {
                        onChange(cfg.copy(paydayValue = it.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(1, 31) ?: 0))
                    }, KeyboardType.Number)
                }
            ))
        }
        PayslipPreviewLine(cfg)
    }
}

/** "Current payslip period: … · paid …" for a config, clamped safely for any month length. */
@Composable
fun PayslipPreviewLine(cfg: PayslipConfig) {
    val ios = LocalIos.current
    val p = PayPeriods.periodContaining(Dates.today(), cfg)
    Text(
        "Current payslip period: ${Format.shortDay(p.start)} – ${Format.shortDay(p.endInclusive)} (${p.days} days), paid ${Format.day(p.payDate)}",
        style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel
    )
}

@Composable
private fun ModeAndRate(mode: AllowanceMode, rate: Double, onMode: (AllowanceMode) -> Unit, onRate: (Double) -> Unit, label: String) {
    val modes = AllowanceMode.entries
    SegmentedControl(modes.map { it.unit }, modes.indexOf(mode), Modifier.fillMaxWidth()) { onMode(modes[it]) }
    Spacer(Modifier.height(8.dp))
    FieldRow("$label (${mode.unit})", if (rate == 0.0) "" else Format.plain(rate), { onRate(cleanDecimal(it).toDoubleOrNull() ?: 0.0) }, KeyboardType.Decimal)
}

/** Sunday premium, night allowance and custom allowances — all optional and off by default. */
@Composable
fun AllowanceEditor(cfg: AllowanceConfig, onChange: (AllowanceConfig) -> Unit) {
    val ios = LocalIos.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        InsetGroup(header = "Sunday premium", rows = buildList<@Composable () -> Unit> {
            add { SwitchRow("Pay a Sunday premium", cfg.sunday.enabled) { onChange(cfg.copy(sunday = cfg.sunday.copy(enabled = it))) } }
            if (cfg.sunday.enabled) add {
                Column(Modifier.padding(16.dp)) {
                    ModeAndRate(cfg.sunday.mode, cfg.sunday.rate,
                        { onChange(cfg.copy(sunday = cfg.sunday.copy(mode = it))) },
                        { onChange(cfg.copy(sunday = cfg.sunday.copy(rate = it))) }, "Sunday rate")
                }
            }
        })
        InsetGroup(
            header = "Night shift allowance",
            footer = if (cfg.night.enabled) "Tick “Night shift” on a shift to apply it. Window: ${cfg.nightStartHour}:00–${cfg.nightEndHour}:00." else null,
            rows = buildList<@Composable () -> Unit> {
                add { SwitchRow("Pay a night shift allowance", cfg.night.enabled) { onChange(cfg.copy(night = cfg.night.copy(enabled = it))) } }
                if (cfg.night.enabled) add {
                    Column(Modifier.padding(16.dp)) {
                        ModeAndRate(cfg.night.mode, cfg.night.rate,
                            { onChange(cfg.copy(night = cfg.night.copy(mode = it))) },
                            { onChange(cfg.copy(night = cfg.night.copy(rate = it))) }, "Night rate")
                    }
                }
            })
        CustomAllowanceEditor(cfg.custom) { onChange(cfg.copy(custom = it)) }
    }
}

@Composable
private fun CustomAllowanceEditor(list: List<CustomAllowance>, onChange: (List<CustomAllowance>) -> Unit) {
    val ios = LocalIos.current
    InsetGroup(
        header = "Custom allowances",
        footer = "e.g. Bank Holiday, On-Call, Unsociable Hours. Tick them on individual shifts when you edit a day.",
        rows = buildList<@Composable () -> Unit> {
            list.forEachIndexed { i, a ->
                add {
                    Column(Modifier.padding(16.dp)) {
                        FieldRow("Name", a.name, { n -> onChange(list.toMutableList().also { it[i] = a.copy(name = n.take(30)) }) })
                        ModeAndRate(a.mode, a.rate,
                            { m -> onChange(list.toMutableList().also { it[i] = a.copy(mode = m) }) },
                            { r -> onChange(list.toMutableList().also { it[i] = a.copy(rate = r) }) }, "Rate")
                        Spacer(Modifier.height(4.dp))
                        PlainButton("Remove", onClick = { onChange(list.toMutableList().also { it.removeAt(i) }) }, destructive = true)
                    }
                }
            }
            add { NavRow("Add custom allowance", showChevron = false, titleColor = ios.blue, onClick = {
                if (list.size < 8) onChange(list + CustomAllowance("Allowance ${list.size + 1}"))
            }) }
        }
    )
}

/** Compact one-line description of the configured allowances. */
fun allowanceSummary(cfg: AllowanceConfig): String {
    val parts = buildList {
        if (cfg.sunday.enabled) add("Sunday ${rateText(cfg.sunday)}")
        if (cfg.night.enabled) add("Night ${rateText(cfg.night)}")
        cfg.custom.forEach { add("${it.name} ${rateText(AllowanceRule(true, it.mode, it.rate))}") }
    }
    return if (parts.isEmpty()) "None" else parts.joinToString(", ")
}

private fun rateText(r: AllowanceRule) = when (r.mode) {
    AllowanceMode.PERCENT -> "${Format.plain(r.rate)}%"
    AllowanceMode.PER_HOUR -> "£${Format.plain(r.rate)}/hr"
    AllowanceMode.PER_SHIFT -> "£${Format.plain(r.rate)}/shift"
}
