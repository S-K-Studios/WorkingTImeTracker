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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.worktracker.domain.PayslipCountdown
import com.worktracker.ui.theme.CardShape
import com.worktracker.ui.theme.LocalIos
import com.worktracker.ui.theme.MinTouch

/**
 * Payslip cut-off indicator for the Home screen: days left, cut-off date and payday, with calm copy.
 * Tapping opens Settings so the cut-off rule can be changed.
 */
@Composable
fun PayslipCutOffPill(countdown: PayslipCountdown, onClick: () -> Unit) {
    val ios = LocalIos.current
    val accent = if (countdown.urgent) ios.orange else ios.blue
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(CardShape)
            .background(accent.copy(alpha = 0.10f))
            .border(BorderStroke(0.5.dp, accent.copy(alpha = 0.35f)), CardShape)
            .heightIn(min = MinTouch)
            .clickable { haptics.tick(); onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.EventAvailable, contentDescription = null, tint = accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(countdown.headline, style = MaterialTheme.typography.titleMedium, color = ios.label)
            Text(countdown.detail, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            Text(countdown.reassurance, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Change cut-off", tint = ios.tertiaryLabel)
    }
}

/** Small "everything stays on this device" badge. */
@Composable
fun OfflineBadge() {
    val ios = LocalIos.current
    StatusPill("Offline · private", ios.green)
}

/** Calm empty state: icon, short title, helpful sentence, optional direct action. */
@Composable
fun EmptyStateCard(
    title: String,
    body: String,
    icon: ImageVector = Icons.Outlined.AccessTime,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val ios = LocalIos.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(CardShape).background(ios.card)
            .border(0.5.dp, ios.separator, CardShape)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ios.tertiaryLabel)
        Text(title, style = MaterialTheme.typography.titleMedium, color = ios.label, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = ios.secondaryLabel,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            PrimaryButton(actionLabel, onClick = onAction)
        }
    }
}

/** Compact 48dp quick-overtime chips: add 30 minutes or an hour to today in one tap. */
@Composable
fun OvertimeChips(onAdd: (minutes: Int) -> Unit) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(30 to "+30m", 60 to "+1h").forEach { (minutes, label) ->
            Row(
                Modifier.weight(1f).heightIn(min = MinTouch)
                    .clip(CardShape)
                    .background(ios.field)
                    .border(BorderStroke(0.5.dp, ios.separator), CardShape)
                    .clickable { haptics.tick(); onAdd(minutes) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = ios.blue, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp))
                Text("overtime", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            }
        }
    }
}
