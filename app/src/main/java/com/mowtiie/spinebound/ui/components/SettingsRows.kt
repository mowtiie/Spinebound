package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R

// One setting. Which composable draws it depends on what it does.
internal sealed interface SettingRow {
    val title: String

    data class Toggle(
        override val title: String,
        val isChecked: Boolean,
        val onChange: (Boolean) -> Unit,
        val summary: String? = null,
        val isEnabled: Boolean = true
    ) : SettingRow

    // Without onClick it only shows information.
    data class Entry(
        override val title: String,
        val summary: String? = null,
        val onClick: (() -> Unit)? = null,
        val isEnabled: Boolean = true,
        // The summary tells of something that went wrong.
        val isError: Boolean = false
    ) : SettingRow
}

// A headed group of rows with segmented gaps between them.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsGroup(title: String, rows: List<SettingRow>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Text(
            text = title,
            modifier = Modifier
                .padding(top = 16.dp, bottom = 8.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        rows.forEachIndexed { index, row ->
            // Nor does it change shape, which would break up the group.
            val segment = ListItemDefaults.segmentedShapes(index, rows.size)
            val shapes = segment.copy(selectedShape = segment.shape)
            // A switch says whether its row is on, so the row itself keeps one color, also when disabled.
            val colors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                selectedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                selectedContentColor = MaterialTheme.colorScheme.onSurface,
                selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
            when (row) {
                is SettingRow.Toggle -> ListItem(
                    checked = row.isChecked,
                    onCheckedChange = row.onChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = row.isEnabled,
                    shapes = shapes,
                    colors = colors,
                    supportingContent = row.summary?.let { { Text(it) } },
                    trailingContent = {
                        Switch(checked = row.isChecked, onCheckedChange = null, enabled = row.isEnabled)
                    }
                ) { Text(row.title) }

                is SettingRow.Entry -> EntryRow(row, shapes, colors)
            }
        }
    }
}

// A row that only informs is not a button, to the eye or to a screen reader.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EntryRow(row: SettingRow.Entry, shapes: ListItemShapes, colors: ListItemColors) {
    val supporting: (@Composable () -> Unit)? = row.summary?.let {
        { Text(it, color = if (row.isError) MaterialTheme.colorScheme.error else Color.Unspecified) }
    }
    val onClick = row.onClick
    if (onClick == null) {
        ListItem(
            modifier = Modifier.fillMaxWidth(),
            shapes = shapes,
            colors = colors,
            supportingContent = supporting
        ) { Text(row.title) }
    } else {
        ListItem(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = row.isEnabled,
            shapes = shapes,
            colors = colors,
            supportingContent = supporting
        ) { Text(row.title) }
    }
}

// Picking one of a few options. Choosing closes it, so there is only a button to leave it unchanged.
@Composable
internal fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .selectableGroup()
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(selected = option == selected, role = Role.RadioButton) {
                                onSelected(option)
                                onDismiss()
                            },
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
