package com.mowtiie.spinebound.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.ui.components.Tooltip

// Which books the shelf shows and in what order. Opens at no more than half the screen, and scrolls when a
// large font needs more.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFilterSheet(
    available: List<BookStatus>,
    filters: Set<BookStatus>,
    sort: BookSort,
    layout: LibraryLayout,
    horizontalMargin: Dp,
    onFilterToggle: (BookStatus) -> Unit,
    onFiltersClear: () -> Unit,
    onSortSelect: (BookSort) -> Unit,
    onLayoutSelect: (LibraryLayout) -> Unit,
    onDismiss: () -> Unit
) {
    // Half the screen, drag handle included.
    val maxHeight =
        with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height / 2).toDp() } - DRAG_HANDLE_HEIGHT
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .heightIn(max = maxHeight)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = horizontalMargin, end = horizontalMargin, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionTitle(R.string.library_view)
            LayoutButtons(layout, onLayoutSelect)
            // As tall as the button, so the chips do not move when it comes and goes.
            Row(
                modifier = Modifier.heightIn(min = 48.dp).padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(R.string.library_filter_show, Modifier.weight(1f))
                if (filters.isNotEmpty()) {
                    TextButton(onClick = onFiltersClear) { Text(stringResource(R.string.library_filter_clear)) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.sortedBy { CHIP_ORDER.indexOf(it) }.forEach { status ->
                    OptionChip(stringResource(status.label()), status in filters) { onFilterToggle(status) }
                }
            }
            SectionTitle(R.string.library_sort_by, Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookSort.entries.forEach { option ->
                    OptionChip(stringResource(option.label()), option == sort) { onSortSelect(option) }
                }
            }
        }
    }
}

@Composable
private fun OptionChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (isSelected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp)) }
        } else {
            null
        }
    )
}

// Connected button group: segmented buttons are deprecated in Expressive.
@Composable
private fun LayoutButtons(layout: LibraryLayout, onSelect: (LibraryLayout) -> Unit) {
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        Tooltip(stringResource(R.string.library_layout_grid)) {
            ToggleButton(
                checked = layout == LibraryLayout.GRID,
                onCheckedChange = { onSelect(LibraryLayout.GRID) },
                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                modifier = Modifier.semantics { role = Role.RadioButton }
            ) {
                Icon(
                    painter = painterResource(
                        if (layout == LibraryLayout.GRID) R.drawable.ic_grid_view_filled else R.drawable.ic_grid_view
                    ),
                    contentDescription = stringResource(R.string.library_layout_grid),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
        Tooltip(stringResource(R.string.library_layout_list)) {
            ToggleButton(
                checked = layout == LibraryLayout.LIST,
                onCheckedChange = { onSelect(LibraryLayout.LIST) },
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

@StringRes
internal fun BookSort.label(): Int = when (this) {
    BookSort.TITLE -> R.string.library_sort_title
    BookSort.AUTHOR -> R.string.library_sort_author
    BookSort.RECENTLY_READ -> R.string.library_sort_recently_read
    BookSort.DATE_ADDED -> R.string.library_sort_date_added
}

private val DRAG_HANDLE_HEIGHT = 48.dp

// Following a book from unread to read, with Missing apart at the end.
private val CHIP_ORDER = listOf(BookStatus.NOT_STARTED, BookStatus.READING, BookStatus.FINISHED, BookStatus.MISSING)

@Composable
private fun SectionTitle(title: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(title),
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}
