package com.mowtiie.spinebound.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.ui.components.Tooltip

@Composable
internal fun LibraryControls(
    sort: BookSort,
    layout: LibraryLayout,
    onSortSelected: (BookSort) -> Unit,
    onLayoutSelected: (LibraryLayout) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        var isMenuOpen by remember { mutableStateOf(false) }
        Box {
            FilterChip(
                selected = true,
                onClick = { isMenuOpen = true },
                label = { Text(stringResource(sort.label())) },
                trailingIcon = { Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null) }
            )
            DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                BookSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label())) },
                        leadingIcon = {
                            if (option == sort) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                        },
                        onClick = {
                            isMenuOpen = false
                            onSortSelected(option)
                        }
                    )
                }
            }
        }

        // Connected button group: segmented buttons are deprecated in Expressive.
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            Tooltip(stringResource(R.string.library_layout_grid)) {
                ToggleButton(
                    checked = layout == LibraryLayout.GRID,
                    onCheckedChange = { onLayoutSelected(LibraryLayout.GRID) },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    modifier = Modifier.semantics { role = Role.RadioButton }
                ) {
                    Icon(
                        painter = painterResource(
                            if (layout ==
                                LibraryLayout.GRID
                            ) {
                                R.drawable.ic_grid_view_filled
                            } else {
                                R.drawable.ic_grid_view
                            }
                        ),
                        contentDescription = stringResource(R.string.library_layout_grid),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            Tooltip(stringResource(R.string.library_layout_list)) {
                ToggleButton(
                    checked = layout == LibraryLayout.LIST,
                    onCheckedChange = { onLayoutSelected(LibraryLayout.LIST) },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    modifier = Modifier.semantics { role = Role.RadioButton }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_list),
                        contentDescription = stringResource(R.string.library_layout_list),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@StringRes
private fun BookSort.label(): Int = when (this) {
    BookSort.TITLE -> R.string.library_sort_title
    BookSort.AUTHOR -> R.string.library_sort_author
    BookSort.RECENTLY_READ -> R.string.library_sort_recently_read
    BookSort.DATE_ADDED -> R.string.library_sort_date_added
}
