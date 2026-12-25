@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.library

import android.content.res.Configuration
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.ui.components.ModalSidePanel
import com.mowtiie.spinebound.ui.components.OptionChip
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.SortDirectionButtons
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.reader.SwitchRow
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

// Which books the shelf shows and in what order. Opens as tall as its content, up to the full screen height.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryFilterSheet(
    available: List<BookStatus>,
    filters: Set<BookStatus>,
    isFavoritesOnly: Boolean,
    sort: BookSort,
    sortDirection: SortDirection,
    layout: LibraryLayout,
    progressStyle: ProgressStyle,
    progressOnlyReading: Boolean,
    groupLevel: GroupLevel?,
    groupValues: Map<GroupField, List<String>>,
    horizontalMargin: Dp,
    onGroupFieldSelect: (GroupField?) -> Unit,
    onGroupValueSelect: (String?) -> Unit,
    onFilterToggle: (BookStatus) -> Unit,
    onFavoritesToggle: () -> Unit,
    onFiltersClear: () -> Unit,
    onSortSelect: (BookSort) -> Unit,
    onSortDirectionSelect: (SortDirection) -> Unit,
    onLayoutSelect: (LibraryLayout) -> Unit,
    onProgressStyleSelect: (ProgressStyle) -> Unit,
    onProgressOnlyReadingChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val content: @Composable () -> Unit = {
        FilterSheetContent(
            available, filters, isFavoritesOnly, sort, sortDirection, layout, progressStyle, progressOnlyReading,
            groupLevel, groupValues, horizontalMargin, onGroupFieldSelect, onGroupValueSelect,
            onFilterToggle, onFavoritesToggle,
            onFiltersClear, onSortSelect, onSortDirectionSelect, onLayoutSelect, onProgressStyleSelect,
            onProgressOnlyReadingChange
        )
    }
    if (isAtLeastExpanded()) {
        ModalSidePanel(onDismiss, title = stringResource(R.string.library_filter_sort)) { content() }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheetContent(
    available: List<BookStatus>,
    filters: Set<BookStatus>,
    isFavoritesOnly: Boolean,
    sort: BookSort,
    sortDirection: SortDirection,
    layout: LibraryLayout,
    progressStyle: ProgressStyle,
    progressOnlyReading: Boolean,
    groupLevel: GroupLevel?,
    groupValues: Map<GroupField, List<String>>,
    horizontalMargin: Dp,
    onGroupFieldSelect: (GroupField?) -> Unit,
    onGroupValueSelect: (String?) -> Unit,
    onFilterToggle: (BookStatus) -> Unit,
    onFavoritesToggle: () -> Unit,
    onFiltersClear: () -> Unit,
    onSortSelect: (BookSort) -> Unit,
    onSortDirectionSelect: (SortDirection) -> Unit,
    onLayoutSelect: (LibraryLayout) -> Unit,
    onProgressStyleSelect: (ProgressStyle) -> Unit,
    onProgressOnlyReadingChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .navigationBarsPadding()
            // Only when the screen is too short for everything, as in landscape or with a very large font.
            .verticalScroll(rememberScrollState())
            .padding(start = horizontalMargin, end = horizontalMargin, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // As tall as the button, so the chips do not move when it comes and goes.
        Row(modifier = Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(R.string.library_filter_show, Modifier.weight(1f))
            if (filters.isNotEmpty() || isFavoritesOnly || groupLevel?.value != null) {
                FilledTonalButton(onClick = onFiltersClear, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.library_filter_clear))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionChip(stringResource(R.string.library_filter_favorites), isFavoritesOnly, onFavoritesToggle)
            available.sortedBy { CHIP_ORDER.indexOf(it) }.forEach { status ->
                OptionChip(stringResource(status.label()), status in filters) { onFilterToggle(status) }
            }
        }
        // The grouping is a block of its own, so its chips are not taken for more filters.
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        GroupBy(groupLevel, groupValues, onGroupFieldSelect, onGroupValueSelect)
        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(R.string.library_sort_by, Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BookSort.entries.forEach { option ->
                OptionChip(stringResource(option.label()), option == sort) { onSortSelect(option) }
            }
        }
        SortDirectionButtons(sort.defaultDirection, sortDirection, { it.label(sort) }, onSortDirectionSelect)
        SectionTitle(R.string.library_layout, Modifier.padding(top = 8.dp))
        LayoutButtons(layout, onLayoutSelect)
        if (layout.isGrid) {
            // Progress has choices of its own, set off from the layout.
            HorizontalDivider(Modifier.padding(top = 8.dp))
            SectionTitle(R.string.library_progress, Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressStyle.entries.forEach { style ->
                    OptionChip(stringResource(style.label()), style == progressStyle) { onProgressStyleSelect(style) }
                }
            }
            if (progressStyle != ProgressStyle.NONE) {
                SwitchRow(R.string.library_progress_only_reading, progressOnlyReading, onProgressOnlyReadingChange)
            }
        }
    }
}

// The field the shelf is grouped by, as chips; tapping the chosen one takes the grouping away. Once there is one,
// what to do with it: a section for each value, or only the books of one.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupBy(
    level: GroupLevel?,
    values: Map<GroupField, List<String>>,
    onFieldSelect: (GroupField?) -> Unit,
    onValueSelect: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.library_group_by),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupField.entries.forEach { field ->
                val isSelected = level?.field == field
                OptionChip(stringResource(field.label()), isSelected) { onFieldSelect(if (isSelected) null else field) }
            }
        }
        if (level != null) {
            ValueDropdown(
                level.field,
                level.value,
                values[level.field].orEmpty(),
                onValueSelect,
                Modifier.fillMaxWidth()
            )
        }
    }
}

// The value to keep the books of, or all of them with a section each.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ValueDropdown(
    field: GroupField,
    value: String?,
    values: List<String>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val allLabel = stringResource(field.allLabel())
    var isExpanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = { isExpanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = value ?: allLabel,
            onValueChange = {},
            label = { Text(stringResource(field.label())) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            // A long name wraps rather than being cut off.
            maxLines = 2,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) }
        )
        ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            DropdownMenuItem(
                text = { Text(allLabel) },
                onClick = {
                    onSelect(null)
                    isExpanded = false
                },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
            )
            values.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        onSelect(option)
                        isExpanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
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

@StringRes
private fun SortDirection.label(sort: BookSort): Int = when (sort) {
    BookSort.TITLE, BookSort.AUTHOR ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_a_to_z else R.string.library_sort_z_to_a

    BookSort.RECENTLY_READ, BookSort.DATE_ADDED ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_oldest_first else R.string.library_sort_newest_first

    BookSort.RATING ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_lowest_first else R.string.library_sort_highest_first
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
private fun ProgressStyle.label(): Int = when (this) {
    ProgressStyle.NONE -> R.string.library_progress_none
    ProgressStyle.BAR -> R.string.library_progress_bar
    ProgressStyle.PERCENTAGE -> R.string.library_progress_percentage
    ProgressStyle.BOTH -> R.string.library_progress_both
}

@StringRes
internal fun GroupField.label(): Int = when (this) {
    GroupField.AUTHOR -> R.string.library_group_author
    GroupField.PUBLISHER -> R.string.library_group_publisher
    GroupField.SERIES -> R.string.library_group_series
    GroupField.TAGS -> R.string.library_group_tags
}

@StringRes
internal fun GroupField.allLabel(): Int = when (this) {
    GroupField.AUTHOR -> R.string.library_group_all_authors
    GroupField.PUBLISHER -> R.string.library_group_all_publishers
    GroupField.SERIES -> R.string.library_group_all_series
    GroupField.TAGS -> R.string.library_group_all_tags
}

@StringRes
internal fun BookStatus.label(): Int = when (this) {
    BookStatus.READING -> R.string.library_filter_reading
    BookStatus.NOT_STARTED -> R.string.library_filter_not_started
    BookStatus.FINISHED -> R.string.library_filter_finished
    BookStatus.MISSING -> R.string.library_filter_missing
}

@StringRes
internal fun BookSort.label(): Int = when (this) {
    BookSort.TITLE -> R.string.library_sort_title
    BookSort.AUTHOR -> R.string.library_sort_author
    BookSort.RECENTLY_READ -> R.string.library_sort_recently_read
    BookSort.DATE_ADDED -> R.string.library_sort_date_added
    BookSort.RATING -> R.string.library_sort_rating
}

// Following a book from unread to read, with Missing apart at the end.
private val CHIP_ORDER = listOf(BookStatus.NOT_STARTED, BookStatus.READING, BookStatus.FINISHED, BookStatus.MISSING)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", showBackground = true, widthDp = 640)
@Composable
private fun FilterSheetContentPreview() {
    SpineboundTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            FilterSheetContent(
                available = BookStatus.entries,
                filters = setOf(BookStatus.READING),
                isFavoritesOnly = true,
                sort = BookSort.RECENTLY_READ,
                sortDirection = SortDirection.DESCENDING,
                layout = LibraryLayout.COVERS,
                progressStyle = ProgressStyle.BOTH,
                progressOnlyReading = true,
                groupLevel = GroupLevel(GroupField.AUTHOR),
                groupValues = mapOf(GroupField.AUTHOR to listOf("Jane Austen")),
                horizontalMargin = 16.dp,
                onGroupFieldSelect = {},
                onGroupValueSelect = {},
                onFilterToggle = {},
                onFavoritesToggle = {},
                onFiltersClear = {},
                onSortSelect = {},
                onSortDirectionSelect = {},
                onLayoutSelect = {},
                onProgressStyleSelect = {},
                onProgressOnlyReadingChange = {}
            )
        }
    }
}
