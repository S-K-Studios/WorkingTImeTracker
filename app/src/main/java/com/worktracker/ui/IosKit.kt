package com.worktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.animateContentSize
import com.worktracker.ui.theme.CardShape
import com.worktracker.ui.theme.MinTouch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.worktracker.ui.theme.LocalIos

/** A full screen with a grouped background and an iOS large title, scrolling vertically. */
@Composable
fun IosScreen(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val ios = LocalIos.current
    Column(
        Modifier
            .fillMaxSize()
            .background(ios.groupedBackground)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            color = ios.label,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp)
        )
        content()
    }
}

@Composable
fun SectionHeader(text: String) {
    val ios = LocalIos.current
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = ios.secondaryLabel,
        modifier = Modifier.padding(start = 32.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)
    )
}

/**
 * A distinct section container: a clearly visible 1.5dp outline (>= 3:1 against the page in both
 * themes), a subtle fill that sets it apart from the page, and rounded [CardShape] corners. Wrap a
 * [CollapsibleHeader] + its body (or any group of rows) in it.
 */
@Composable
fun SectionBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val ios = LocalIos.current
    Column(
        modifier
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(ios.field.copy(alpha = 0.45f))
            .border(1.5.dp, ios.outline, CardShape)
            .animateContentSize()
            .padding(bottom = 6.dp)
    ) { content() }
}

/** A tappable section title (inside a [SectionBox]) with a disclosure chevron, for collapsible groups. */
@Composable
fun CollapsibleHeader(title: String, expanded: Boolean, subtitle: String? = null, onToggle: () -> Unit) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    val chevron by androidx.compose.animation.core.animateFloatAsState(
        if (expanded) 90f else 0f, androidx.compose.animation.core.tween(180), label = "chevron"
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinTouch).clickable { haptics.tick(); onToggle() }
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ios.label)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp))
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = ios.secondaryLabel,
            modifier = Modifier.rotate(chevron)
        )
    }
}

/** Smoothly expands / collapses a section's body (use under a [CollapsibleHeader]). */
@Composable
fun AnimatedSection(expanded: Boolean, content: @Composable () -> Unit) {
    androidx.compose.animation.AnimatedVisibility(
        visible = expanded,
        enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(220)) +
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)),
        exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(180)) +
            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))
    ) {
        Column { content() }
    }
}

@Composable
fun SectionFooter(text: String) {
    val ios = LocalIos.current
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = ios.secondaryLabel,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 2.dp)
    )
}

/** The classic iOS grouped, rounded, inset container with hairline separators between rows. */
@Composable
fun InsetGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    rows: List<@Composable () -> Unit>
) {
    val ios = LocalIos.current
    if (header != null) SectionHeader(header)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(CardShape)
            .border(0.5.dp, ios.separator, CardShape)
            .animateContentSize()
            .background(ios.card)
    ) {
        rows.forEachIndexed { i, row ->
            row()
            if (i < rows.lastIndex) {
                Box(
                    Modifier
                        .padding(start = 16.dp)
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(ios.separator)
                )
            }
        }
    }
    if (footer != null) SectionFooter(footer)
}

/** A label + right-aligned value row (used for stats). */
@Composable
fun ValueRow(label: String, value: String, valueColor: Color? = null, bold: Boolean = false) {
    val ios = LocalIos.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinTouch).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ios.label,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge,
            color = valueColor ?: ios.secondaryLabel,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** A tappable row with optional trailing value and a chevron. */
@Composable
fun NavRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color? = null,
    titleColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { if (titleColor == ios.red) haptics.warn() else haptics.tick(); onClick() } else Modifier)
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor ?: ios.label)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
        }
        if (trailing != null) trailing()
        if (value != null) Text(value, style = MaterialTheme.typography.bodyLarge, color = valueColor ?: ios.secondaryLabel)
        if (showChevron && onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = ios.tertiaryLabel)
        }
    }
}

/** A row that shows a blue checkmark when [selected]; used for single-choice lists. */
@Composable
fun SelectionRow(title: String, selected: Boolean, subtitle: String? = null, onClick: () -> Unit) {
    val ios = LocalIos.current
    NavRow(
        title = title,
        subtitle = subtitle,
        showChevron = false,
        onClick = onClick,
        trailing = { if (selected) Icon(Icons.Filled.Check, null, tint = ios.blue) }
    )
}

@Composable
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = ios.label)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
        }
        Switch(
            checked = checked, onCheckedChange = { haptics.tick(); onChange(it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ios.onAccent,
                checkedTrackColor = ios.green,
                checkedBorderColor = ios.green,
                uncheckedThumbColor = ios.secondaryLabel,
                uncheckedTrackColor = ios.field,
                uncheckedBorderColor = ios.separator
            )
        )
    }
}

/** iOS segmented control. */
@Composable
fun SegmentedControl(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(ios.field).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { i, opt ->
            val sel = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) ios.card else Color.Transparent)
                    .clickable { if (!sel) haptics.tick(); onSelect(i) }
                    .heightIn(min = MinTouch),
                contentAlignment = Alignment.Center
            ) {
                Text(opt, style = MaterialTheme.typography.bodyMedium, color = ios.label,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Box(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(if (enabled) ios.blue else ios.field)
            .clickable(enabled = enabled) { haptics.confirm(); onClick() }
            .defaultMinSize(minHeight = MinTouch)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) ios.onAccent else ios.tertiaryLabel)
    }
}

/** Full-width red destructive button, filled; greys out when disabled. */
@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Box(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(if (enabled) ios.red else ios.field)
            .clickable(enabled = enabled) { haptics.warn(); onClick() }
            .defaultMinSize(minHeight = MinTouch)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) ios.onAccent else ios.tertiaryLabel)
    }
}

/** A borderless full-width text action (optionally destructive/red). */
@Composable
fun PlainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, destructive: Boolean = false) {
    val ios = LocalIos.current
    val haptics = rememberHaptics()
    Box(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(ios.card)
            .clickable { if (destructive) haptics.warn() else haptics.tick(); onClick() }
            .defaultMinSize(minHeight = MinTouch)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge,
            color = if (destructive) ios.red else ios.blue, fontWeight = FontWeight.Normal)
    }
}

/** iOS-style rounded filled text field. */
@Composable
fun IosField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None
) {
    val ios = LocalIos.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ios.label),
        cursorBrush = SolidColor(ios.blue),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        modifier = modifier,
        decorationBox = { inner ->
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(ios.field)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = ios.tertiaryLabel)
                inner()
            }
        }
    )
}

/** A titled field row used inside forms: label above a full-width field. */
@Composable
fun FieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None
) {
    val ios = LocalIos.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel,
            modifier = Modifier.padding(bottom = 6.dp))
        IosField(value, onValueChange, label, Modifier.fillMaxWidth(), keyboardType, visualTransformation = visualTransformation)
    }
}

@Composable
fun ContentPadding(content: @Composable () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp)) { content() }
}
