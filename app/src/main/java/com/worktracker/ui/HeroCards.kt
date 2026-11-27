package com.worktracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.animateContentSize
import com.worktracker.ui.theme.CardShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.worktracker.domain.DayCell
import com.worktracker.domain.DayStatus
import com.worktracker.domain.PeriodSummary
import com.worktracker.ui.theme.FigureStyle
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Format

/** The app logo (clock dial with a progress arc) drawn in Compose, for headers and About. */
@Composable
fun AppLogoMark(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val ios = LocalIos.current
    val track = ios.separator
    val arc = ios.blue
    val hands = ios.label
    Canvas(modifier.size(size).semantics { contentDescription = "Work Time Tracker logo" }) {
        val w = this.size.minDimension
        val stroke = w * 0.11f
        val inset = stroke / 2 + w * 0.06f
        val arcSize = Size(w - inset * 2, w - inset * 2)
        val topLeft = Offset(inset, inset)
        drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        drawArc(arc, -90f, 270f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        val c = Offset(w / 2, w / 2)
        drawLine(hands, c, Offset(c.x, c.y - w * 0.24f), w * 0.07f, StrokeCap.Round)
        drawLine(hands, c, Offset(c.x + w * 0.15f, c.y + w * 0.1f), w * 0.07f, StrokeCap.Round)
        drawCircle(arc, w * 0.06f, c)
    }
}

/** A small rounded status pill (shift type, state). */
@Composable
fun StatusPill(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** Hero card: where today stands, today's estimate, and the one action that makes sense next. */
@Composable
fun TodayHeroCard(
    cell: DayCell,
    rate: Double,
    netRatio: Double?,
    onPrimary: () -> Unit,
    onEdit: () -> Unit,
    /** Adds this many overtime minutes to today (null hides the +30m / +1h chips). */
    onOvertime: ((Int) -> Unit)? = null
) {
    val ios = LocalIos.current
    val (statusText, statusColor) = statusFor(cell)
    val payable = when (cell.status) {
        DayStatus.WORKED_CONFIRMED -> cell.paidHours
        DayStatus.WORKED_PENDING -> cell.expectedHours
        DayStatus.ANNUAL_LEAVE, DayStatus.BANK_HOLIDAY, DayStatus.INDUCTION -> cell.hours
        else -> 0.0
    }
    val gross = payable * rate
    val canConfirm = cell.status == DayStatus.WORKED_PENDING && cell.expectedHours > 0.0
    val actionLabel = when {
        canConfirm -> "Log Today's Pattern · ${Format.hours(cell.expectedHours)}"
        cell.status == DayStatus.REST -> "Add shift"
        else -> "Edit shift"
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(CardShape).background(ios.card).border(0.5.dp, ios.separator, CardShape).animateContentSize().padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLogoMark(size = 28.dp)
            Spacer(Modifier.width(10.dp))
            Text("Today · ${Format.shortDay(cell.epochDay)}", style = MaterialTheme.typography.titleMedium,
                color = ios.label, modifier = Modifier.weight(1f))
            StatusPill(statusText, statusColor)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                Text("Est. gross", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
                Text(Format.money(gross), style = FigureStyle, color = ios.label)
            }
            if (netRatio != null && gross > 0.0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("Est. net", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
                    Text(Format.money(gross * netRatio), style = FigureStyle, color = ios.blue)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .clip(CardShape)
                .background(if (canConfirm) ios.blue else ios.field)
                .clickable(onClick = if (canConfirm) onPrimary else onEdit),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelLarge,
                color = if (canConfirm) ios.onAccent else ios.label)
        }
        if (onOvertime != null) {
            Spacer(Modifier.height(10.dp))
            OvertimeChips(onOvertime)
        }
        if (canConfirm) {
            Text(
                "Change hours",
                style = MaterialTheme.typography.bodyMedium, color = ios.blue, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onEdit)
                    .padding(top = 14.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** Headline pay card for a period: take-home up front, then Gross / Tax / NI side by side. */
@Composable
fun PeriodSummaryCard(
    header: String,
    s: PeriodSummary,
    showTakeHome: Boolean = true,
    onToggleTakeHome: (() -> Unit)? = null
) {
    val ios = LocalIos.current
    SectionHeader(header)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(CardShape).background(ios.card).border(0.5.dp, ios.separator, CardShape).animateContentSize().padding(18.dp)
    ) {
        if (!showTakeHome) {
            // Gross pay + allowances is always the authoritative headline.
            Text("Gross pay · incl. allowances", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            Text(Format.money(s.gross), style = FigureStyle, color = ios.label)
            if (s.allowances > 0.0) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure("Base pay", Format.money(s.gross - s.allowances - s.ssp), ios.label, Modifier.weight(1f))
                    Figure("Allowances", Format.money(s.allowances), ios.label, Modifier.weight(1f))
                }
            }
        } else {
            Text("Gross pay · incl. allowances", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            Text(Format.money(s.gross), style = FigureStyle, color = ios.label)
            Spacer(Modifier.height(14.dp))
            Text("Estimated take-home", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            Text(Format.money(s.takeHome), style = MaterialTheme.typography.titleLarge, color = ios.blue)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Figure("Tax (est.)", "− " + Format.money(s.incomeTax), ios.red, Modifier.weight(1f))
                Figure("NI (est.)", "− " + Format.money(s.nationalInsurance), ios.red, Modifier.weight(1f))
                Figure("Pension", "− " + Format.money(s.pension), ios.red, Modifier.weight(1f))
            }
        }
        if (showTakeHome && s.studentLoan > 0.0) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("Student loan (est.)", style = MaterialTheme.typography.bodySmall,
                    color = ios.secondaryLabel, modifier = Modifier.weight(1f))
                Text("− " + Format.money(s.studentLoan), style = MaterialTheme.typography.bodySmall, color = ios.red)
            }
        }
        if (onToggleTakeHome != null) {
            Text(
                if (showTakeHome) "Hide estimated take-home" else "Show estimated take-home",
                style = MaterialTheme.typography.bodyMedium, color = ios.blue, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onToggleTakeHome)
                    .padding(top = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Start
            )
        }
        if (showTakeHome) {
            Text(
                "Estimate — not an official HMRC or payroll figure.",
                style = MaterialTheme.typography.bodySmall, color = ios.tertiaryLabel
            )
        }
    }
}

@Composable
private fun Figure(label: String, value: String, color: Color, modifier: Modifier) {
    val ios = LocalIos.current
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
    }
}
