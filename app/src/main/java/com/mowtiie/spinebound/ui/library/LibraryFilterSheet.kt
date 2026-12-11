package com.mowtiie.spinebound.ui.library

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.ToggleButtonDefaults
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
            // As tall as the button, so the chips do not move when it comes and goes.
            Row(
                modifier = Modifier.heightIn(min = 48.dp),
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
            SectionTitle(R.string.library_layout, Modifier.padding(top = 8.dp))
            LayoutButtons(layout, onLayoutSelect)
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
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(
            ButtonGroupDefaults.ConnectedSpaceBetween,
            Alignment.CenterHorizontally
        )
    ) {
        LayoutOptions.forEachIndexed { index, option ->
            val label = stringResource(option.label)
            Tooltip(label) {
                ToggleButton(
                    checked = layout == option.layout,
                    onCheckedChange = { onSelect(option.layout) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        LayoutOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    // The default unchecked container is nearly the sheet's own color.
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.semantics { role = Role.RadioButton }
                ) {
                    Icon(
                        painter = painterResource(
                            if (layout == option.layout && option.filledIcon != null) option.filledIcon else option.icon
                        ),
                        contentDescription = label,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

private class LayoutOption(
    val layout: LibraryLayout,
    @DrawableRes val icon: Int,
    @DrawableRes val filledIcon: Int?,
    @StringRes val label: Int
)

// The filled icon only where the symbol has a separate filled shape; the button's own highlight shows the rest.
private val LayoutOptions = listOf(
    LayoutOption(
        LibraryLayout.GRID,
        R.drawable.ic_grid_view,
        R.drawable.ic_grid_view_filled,
        R.string.library_layout_grid
    ),
    LayoutOption(
        LibraryLayout.COVERS,
        R.drawable.ic_view_comfy,
        R.drawable.ic_view_comfy_filled,
        R.string.library_layout_covers
    ),
    LayoutOption(LibraryLayout.LIST, R.drawable.ic_list, null, R.string.library_layout_list),
    LayoutOption(
        LibraryLayout.DETAILS,
        R.drawable.ic_view_agenda,
        R.drawable.ic_view_agenda_filled,
        R.string.library_layout_details
    )
)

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
