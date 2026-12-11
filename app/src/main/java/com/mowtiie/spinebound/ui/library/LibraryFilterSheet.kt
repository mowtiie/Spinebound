package com.mowtiie.spinebound.ui.library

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus

// Which books the shelf shows and in what order. Opens at no more than half the screen, and scrolls when a
// large font needs more.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFilterSheet(
    available: List<BookStatus>,
    filters: Set<BookStatus>,
    sort: BookSort,
    horizontalMargin: Dp,
    onFilterToggle: (BookStatus) -> Unit,
    onFiltersClear: () -> Unit,
    onSortSelect: (BookSort) -> Unit,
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
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(R.string.library_filter_show, Modifier.weight(1f))
                if (filters.isNotEmpty()) {
                    TextButton(onClick = onFiltersClear) { Text(stringResource(R.string.library_filter_clear)) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.sortedBy { CHIP_ORDER.indexOf(it) }.forEach { status ->
                    val isSelected = status in filters
                    FilterChip(
                        selected = isSelected,
                        onClick = { onFilterToggle(status) },
                        label = { Text(stringResource(status.label())) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
            }
            SectionTitle(R.string.library_sort_by, Modifier.padding(top = 8.dp))
            Column(Modifier.selectableGroup()) {
                BookSort.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = option == sort,
                                onClick = { onSortSelect(option) },
                                role = Role.RadioButton
                            ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = option == sort, onClick = null)
                        Text(stringResource(option.label()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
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
