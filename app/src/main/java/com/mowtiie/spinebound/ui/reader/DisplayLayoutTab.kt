package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.ui.components.SectionTitle

private val SWITCH_WIDTH = 52.dp

private val MARGIN_FIELDS = listOf(ReaderValue.SIDE_MARGIN, ReaderValue.VERTICAL_MARGIN)

@Composable
internal fun LayoutTab(
    settings: ReaderSettings,
    textColor: Int,
    pageColor: Int,
    status: StatusReading,
    actions: DisplayActions
) {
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
        if (settings.statusBar) {
            StatusPreview(settings.statusItems, status, Color(textColor), Color(pageColor))
            StatusItemRows(settings.statusItems, actions.onStatusItemToggled)
        }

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

// The sheet covers the bar itself, so this shows what the choices do.
@Composable
private fun StatusPreview(items: Set<StatusItem>, status: StatusReading, textColor: Color, pageColor: Color) {
    Surface(
        color = pageColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}
    ) {
        StatusBar(
            items = items,
            chapterTitle = status.chapterTitle,
            chapterPage = status.chapterPage,
            progression = status.progression,
            color = faintInk(pageColor, textColor),
            modifier = Modifier.padding(vertical = 8.dp),
            // The box is narrower than the bar, so less is left at the sides to fit the same words.
            sidePadding = 12.dp
        )
    }
}

@Composable
private fun StatusItemRows(shown: Set<StatusItem>, onToggle: (StatusItem) -> Unit) {
    Column {
        StatusItem.entries.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = item in shown, role = Role.Checkbox, onValueChange = { onToggle(item) }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(item.label()), Modifier.weight(1f).padding(end = 16.dp))
                // As wide as the switch above, so the two line up.
                Box(Modifier.width(SWITCH_WIDTH), contentAlignment = Alignment.Center) {
                    Checkbox(checked = item in shown, onCheckedChange = null)
                }
            }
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
