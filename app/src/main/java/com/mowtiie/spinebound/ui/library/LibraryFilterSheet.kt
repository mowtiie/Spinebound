package com.mowtiie.spinebound.ui.library

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.mowtiie.spinebound.domain.model.MAX_GROUP_LEVELS
import com.mowtiie.spinebound.ui.components.OptionChip
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

// Which books the shelf shows and in what order. Opens as tall as its content, up to the full screen height.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryFilterSheet(
    available: List<BookStatus>,
    filters: Set<BookStatus>,
    isFavoritesOnly: Boolean,
    sort: BookSort,
    layout: LibraryLayout,
    groupLevels: List<GroupLevel>,
    groupValues: Map<GroupField, List<String>>,
    horizontalMargin: Dp,
    onGroupFieldSelect: (Int, GroupField?) -> Unit,
    onGroupValueSelect: (Int, String?) -> Unit,
    onFilterToggle: (BookStatus) -> Unit,
    onFavoritesToggle: () -> Unit,
    onFiltersClear: () -> Unit,
    onSortSelect: (BookSort) -> Unit,
    onLayoutSelect: (LibraryLayout) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        FilterSheetContent(
            available, filters, isFavoritesOnly, sort, layout, groupLevels, groupValues, horizontalMargin,
            onGroupFieldSelect, onGroupValueSelect, onFilterToggle, onFavoritesToggle, onFiltersClear,
            onSortSelect, onLayoutSelect
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheetContent(
    available: List<BookStatus>,
    filters: Set<BookStatus>,
    isFavoritesOnly: Boolean,
    sort: BookSort,
    layout: LibraryLayout,
    groupLevels: List<GroupLevel>,
    groupValues: Map<GroupField, List<String>>,
    horizontalMargin: Dp,
    onGroupFieldSelect: (Int, GroupField?) -> Unit,
    onGroupValueSelect: (Int, String?) -> Unit,
    onFilterToggle: (BookStatus) -> Unit,
    onFavoritesToggle: () -> Unit,
    onFiltersClear: () -> Unit,
    onSortSelect: (BookSort) -> Unit,
    onLayoutSelect: (LibraryLayout) -> Unit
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
            if (filters.isNotEmpty() || isFavoritesOnly || groupLevels.any { it.value != null }) {
                TextButton(onClick = onFiltersClear) { Text(stringResource(R.string.library_filter_clear)) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionChip(stringResource(R.string.library_filter_favorites), isFavoritesOnly, onFavoritesToggle)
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
        SectionTitle(R.string.library_group_by, Modifier.padding(top = 8.dp))
        GroupBy(groupLevels, groupValues, onGroupFieldSelect, onGroupValueSelect)
        SectionTitle(R.string.library_layout, Modifier.padding(top = 8.dp))
        LayoutButtons(layout, onLayoutSelect)
    }
}

// One row for the field, and one for what to do with it: a section for each value, or only the books of one. A
// second pair appears once the first is set, for grouping inside the groups.
@Composable
private fun GroupBy(
    levels: List<GroupLevel>,
    values: Map<GroupField, List<String>>,
    onFieldSelect: (Int, GroupField?) -> Unit,
    onValueSelect: (Int, String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (index in 0..minOf(levels.size, MAX_GROUP_LEVELS - 1)) {
            val level = levels.getOrNull(index)
            // A field already used above makes no second grouping.
            val fields = GroupField.entries.filter { field ->
                levels.indices.none {
                    it != index &&
                        levels[it].field == field
                }
            }
            if (index > 0) {
                Text(
                    text = stringResource(R.string.library_group_then_by),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                FieldDropdown(level?.field, fields, { onFieldSelect(index, it) }, Modifier.weight(1f))
                if (level != null) {
                    ValueDropdown(
                        level.field,
                        level.value,
                        values[level.field].orEmpty(),
                        { onValueSelect(index, it) },
                        Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FieldDropdown(
    field: GroupField?,
    fields: List<GroupField>,
    onSelect: (GroupField?) -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = { isExpanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = stringResource(field?.label() ?: R.string.library_group_none),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) }
        )
        ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_group_none)) },
                onClick = {
                    onSelect(null)
                    isExpanded = false
                },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
            )
            fields.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label())) },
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

// Typing narrows the list, as there may be hundreds of authors.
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
    var text by remember(value, allLabel) { mutableStateOf(value ?: allLabel) }
    var isExpanded by remember { mutableStateOf(false) }
    // What was chosen shows the whole list, so it can be changed.
    val isTyping = text != allLabel && text != value
    val options = if (isTyping) values.filter { it.contains(text.trim(), ignoreCase = true) } else values
    ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = { isExpanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                isExpanded = true
            },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) }
        )
        ExposedDropdownMenu(
            expanded = isExpanded,
            onDismissRequest = {
                isExpanded = false
                text = value ?: allLabel
            }
        ) {
            if (!isTyping) {
                DropdownMenuItem(
                    text = { Text(allLabel) },
                    onClick = {
                        onSelect(null)
                        isExpanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
@Composable
private fun FilterSheetContentPreview() {
    SpineboundTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            FilterSheetContent(
                available = BookStatus.entries,
                filters = setOf(BookStatus.READING),
                isFavoritesOnly = true,
                sort = BookSort.RECENTLY_READ,
                layout = LibraryLayout.GRID,
                groupLevels = listOf(GroupLevel(GroupField.AUTHOR), GroupLevel(GroupField.SERIES, "Emma")),
                groupValues = mapOf(GroupField.AUTHOR to listOf("Jane Austen"), GroupField.SERIES to listOf("Emma")),
                horizontalMargin = 16.dp,
                onGroupFieldSelect = { _, _ -> },
                onGroupValueSelect = { _, _ -> },
                onFilterToggle = {},
                onFavoritesToggle = {},
                onFiltersClear = {},
                onSortSelect = {},
                onLayoutSelect = {}
            )
        }
    }
}
