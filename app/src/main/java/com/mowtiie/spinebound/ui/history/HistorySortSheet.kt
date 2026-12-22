package com.mowtiie.spinebound.ui.history

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.ui.components.MenuHeading
import com.mowtiie.spinebound.ui.components.OptionChip
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.SortDirectionButtons
import com.mowtiie.spinebound.ui.components.SortItem
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

// How the books read are ordered, in the style of the library's sheet: the field as chips, and under them the two ways
// round. Opens as tall as its content.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistorySortSheet(
    sort: HistorySort,
    direction: SortDirection,
    horizontalMargin: Dp,
    onSortSelect: (HistorySort) -> Unit,
    onDirectionSelect: (SortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        SortSheetContent(sort, direction, horizontalMargin, onSortSelect, onDirectionSelect)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortSheetContent(
    sort: HistorySort,
    direction: SortDirection,
    horizontalMargin: Dp,
    onSortSelect: (HistorySort) -> Unit,
    onDirectionSelect: (SortDirection) -> Unit
) {
    Column(
        modifier = Modifier
            .navigationBarsPadding()
            // Only when the screen is too short for everything, as in landscape or with a very large font.
            .verticalScroll(rememberScrollState())
            .padding(start = horizontalMargin, end = horizontalMargin, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(R.string.history_sort_by)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistorySort.entries.forEach { option ->
                OptionChip(stringResource(option.label()), option == sort) { onSortSelect(option) }
            }
        }
        SortDirectionButtons(
            usual = sort.defaultDirection,
            direction = direction,
            label = { it.label(sort) },
            onSelect = onDirectionSelect
        )
    }
}

// The same choices as the sheet, for a wide window, where a sheet would be mostly empty.
@Composable
internal fun HistorySortMenu(
    isOpen: Boolean,
    sort: HistorySort,
    direction: SortDirection,
    onSortSelect: (HistorySort) -> Unit,
    onDirectionSelect: (SortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    DropdownMenu(expanded = isOpen, onDismissRequest = onDismiss) {
        MenuHeading(R.string.history_sort_by)
        HistorySort.entries.forEach { option ->
            SortItem(stringResource(option.label()), option == sort) {
                onDismiss()
                onSortSelect(option)
            }
        }
        HorizontalDivider()
        // The usual way first, as in the sheet.
        SortDirection.entries.sortedByDescending { it == sort.defaultDirection }.forEach { option ->
            SortItem(stringResource(option.label(sort)), option == direction) {
                onDismiss()
                onDirectionSelect(option)
            }
        }
    }
}

@StringRes
private fun HistorySort.label(): Int = when (this) {
    HistorySort.LAST_READ -> R.string.history_sort_last_read
    HistorySort.TITLE -> R.string.history_sort_title
    HistorySort.AUTHOR -> R.string.history_sort_author
    HistorySort.PROGRESS -> R.string.history_sort_progress
}

@StringRes
private fun SortDirection.label(sort: HistorySort): Int = when (sort) {
    HistorySort.LAST_READ ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_oldest_first else R.string.library_sort_newest_first

    HistorySort.TITLE, HistorySort.AUTHOR ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_a_to_z else R.string.library_sort_z_to_a

    HistorySort.PROGRESS ->
        if (this == SortDirection.ASCENDING) {
            R.string.history_sort_least_read_first
        } else {
            R.string.history_sort_most_read_first
        }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SortSheetContentPreview() {
    SpineboundTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            SortSheetContent(
                sort = HistorySort.PROGRESS,
                direction = SortDirection.DESCENDING,
                horizontalMargin = 16.dp,
                onSortSelect = {},
                onDirectionSelect = {}
            )
        }
    }
}
