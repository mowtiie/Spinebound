package com.mowtiie.spinebound.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.mowtiie.spinebound.domain.model.SortDirection

// The two ways round as a connected pair of toggle buttons, as the library's sheet has them: the one the field usually
// has first, then its reverse, each worded by the caller for the field.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SortDirectionButtons(
    usual: SortDirection,
    direction: SortDirection,
    @StringRes label: (SortDirection) -> Int,
    onSelect: (SortDirection) -> Unit,
    modifier: Modifier = Modifier
) {
    val reverse = if (usual == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        listOf(usual, reverse).forEachIndexed { index, option ->
            ToggleButton(
                checked = direction == option,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                // The default unchecked container is nearly the sheet's own color.
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) { Text(stringResource(label(option))) }
        }
    }
}
