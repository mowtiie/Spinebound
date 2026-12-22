package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.ui.components.SectionTitle

private val MARGIN_FIELDS = listOf(ReaderValue.SIDE_MARGIN, ReaderValue.VERTICAL_MARGIN)

@Composable
internal fun LayoutTab(settings: ReaderSettings, actions: DisplayActions) {
    var isTyping by rememberSaveable { mutableStateOf(false) }
    TabColumn(actions) {
        GroupHeading(R.string.display_margins, settings, SettingsGroup.MARGINS, actions) {
            TypingButton(isTyping) { isTyping = it }
        }
        ValueFields(MARGIN_FIELDS, settings, isTyping, actions.onValueChanged)

        SectionDivider()
        SectionTitle(R.string.display_page_turning)
        ConnectedButtons(ReadingMode.entries, settings.readingMode, actions.onReadingModeSelected) {
            Text(stringResource(it.label()))
        }

        SectionDivider()
        SectionTitle(R.string.display_status_bar)
        SwitchRow(R.string.display_status_bar_show, settings.statusBar, actions.onStatusBarChanged)
        if (settings.statusBar) StatusItemChips(settings.statusItems, actions.onStatusItemToggled)

        SectionDivider()
        ReaderControlsLink(actions.onReaderControlsClick)
    }
}

@Composable
private fun ReaderControlsLink(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.reader_controls))
            Text(
                stringResource(R.string.reader_controls_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun StatusItemChips(shown: Set<StatusItem>, onToggle: (StatusItem) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusItem.entries.forEach { item ->
            val isShown = item in shown
            FilterChip(
                selected = isShown,
                onClick = { onToggle(item) },
                label = { Text(stringResource(item.label())) },
                leadingIcon = if (isShown) {
                    { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                }
            )
        }
    }
}

@StringRes
private fun StatusItem.label(): Int = when (this) {
    StatusItem.CHAPTER -> R.string.status_item_chapter
    StatusItem.PAGE -> R.string.status_item_page
    StatusItem.PERCENT -> R.string.status_item_percent
    StatusItem.CLOCK -> R.string.status_item_clock
    StatusItem.BATTERY -> R.string.status_item_battery
}

@StringRes
private fun ReadingMode.label(): Int = when (this) {
    ReadingMode.PAGINATED -> R.string.display_paginated
    ReadingMode.SCROLL -> R.string.display_scroll
}
