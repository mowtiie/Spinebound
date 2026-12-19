package com.mowtiie.spinebound.ui.history

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.BookSearchResults
import com.mowtiie.spinebound.ui.components.EmptyState
import com.mowtiie.spinebound.ui.components.MenuHeading
import com.mowtiie.spinebound.ui.components.SearchHint
import com.mowtiie.spinebound.ui.components.SearchPanel
import com.mowtiie.spinebound.ui.components.SortItem
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.time.ZoneId
import kotlin.math.roundToInt

// The books that have been read, the latest first, grouped by when. Tap to carry on reading.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(uiState: HistoryUiState, actions: HistoryActions, modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    val searchText = rememberTextFieldState()
    LaunchedEffect(searchText) {
        snapshotFlow { searchText.text.toString() }.collect(actions.onQueryChanged)
    }
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    Box(modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                TopAppBar(
                    title = { AppBarTitle(stringResource(R.string.nav_history)) },
                    navigationIcon = {
                        actions.onMenuClick?.let {
                            TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = it)
                        }
                    },
                    actions = {
                        if (uiState.hasHistory) {
                            TooltipIconButton(
                                R.drawable.ic_search,
                                stringResource(R.string.history_search),
                                onClick = { isSearchOpen = true }
                            )
                            SortMenu(uiState, actions)
                        }
                    },
                    scrollBehavior = scrollBehavior
                )
            }
        ) { innerPadding ->
            when {
                uiState.isLoading -> Unit

                uiState.isEmpty -> NothingRead(Modifier.padding(innerPadding))

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    // A list with no period header to start it needs room above its first row.
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = if (uiState.sort == HistorySort.LAST_READ) 0.dp else 8.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                ) {
                    uiState.groups.forEach { group ->
                        stickyHeader(key = group.period.toString()) { PeriodHeader(group.period) }
                        items(group.books, key = { it.id }) { book ->
                            HistoryRow(book, group.period, actions, Modifier.animateItem())
                        }
                    }
                    items(uiState.entries, key = { it.book.id }) { entry ->
                        HistoryRow(entry.book, entry.period, actions, Modifier.animateItem())
                    }
                }
            }
        }
        if (isSearchOpen) {
            SearchPanel(
                textFieldState = searchText,
                placeholder = stringResource(R.string.history_search_hint),
                isDocked = isAtLeastMedium,
                horizontalMargin = if (isAtLeastMedium) 24.dp else 16.dp,
                hint = {
                    SearchHint(
                        title = stringResource(R.string.history_search_empty_title),
                        body = stringResource(R.string.history_search_empty_hint),
                        modifier = it
                    )
                },
                onClose = { isSearchOpen = false }
            ) { bottomInset -> BookSearchResults(uiState.searchResults, bottomInset, actions.onBookClick) }
        }
    }
}

// The field, and the way round it goes, each with a check on the chosen one. Only the last read goes in periods.
@Composable
private fun SortMenu(uiState: HistoryUiState, actions: HistoryActions) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(R.drawable.ic_sort, stringResource(R.string.history_sort), onClick = { isOpen = true })
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            MenuHeading(R.string.history_sort_by)
            HistorySort.entries.forEach { sort ->
                SortItem(stringResource(sort.label()), sort == uiState.sort) {
                    isOpen = false
                    actions.onSortSelected(sort)
                }
            }
            MenuHeading(R.string.history_sort_order)
            // The field's usual way first, then its reverse, worded for the field.
            val usual = uiState.sort.defaultDirection
            val reverse = if (usual == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING
            listOf(usual, reverse).forEach { direction ->
                SortItem(stringResource(direction.label(uiState.sort)), direction == uiState.sortDirection) {
                    isOpen = false
                    actions.onSortDirectionSelected(direction)
                }
            }
        }
    }
}

private fun HistorySort.label(): Int = when (this) {
    HistorySort.LAST_READ -> R.string.history_sort_last_read
    HistorySort.TITLE -> R.string.history_sort_title
    HistorySort.AUTHOR -> R.string.history_sort_author
    HistorySort.PROGRESS -> R.string.history_sort_progress
}

private fun SortDirection.label(sort: HistorySort): Int = when (sort) {
    HistorySort.LAST_READ ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_oldest_first else R.string.library_sort_newest_first

    HistorySort.TITLE, HistorySort.AUTHOR ->
        if (this == SortDirection.ASCENDING) R.string.library_sort_a_to_z else R.string.library_sort_z_to_a

    HistorySort.PROGRESS ->
        if (this ==
            SortDirection.ASCENDING
        ) {
            R.string.history_sort_least_read_first
        } else {
            R.string.history_sort_most_read_first
        }
}

@Composable
private fun PeriodHeader(period: HistoryPeriod) {
    Text(
        text = period.label(),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun HistoryPeriod.label(): String {
    val context = LocalContext.current
    return when (this) {
        HistoryPeriod.Today -> stringResource(R.string.history_today)

        HistoryPeriod.Yesterday -> stringResource(R.string.history_yesterday)

        HistoryPeriod.ThisWeek -> stringResource(R.string.history_this_week)

        is HistoryPeriod.Month -> DateUtils.formatDateTime(
            context,
            month.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_MONTH_DAY or DateUtils.FORMAT_SHOW_YEAR
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryRow(book: Book, period: HistoryPeriod, actions: HistoryActions, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val openedAt = checkNotNull(book.lastOpenedAt)
    // The time of day for the last two days, and the date after that.
    val lastRead = DateUtils.formatDateTime(
        context,
        openedAt,
        if (period == HistoryPeriod.Today || period == HistoryPeriod.Yesterday) {
            DateUtils.FORMAT_SHOW_TIME
        } else {
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
        }
    )
    val detailsLabel = stringResource(R.string.history_open_details)
    ListItem(
        onClick = { actions.onBookClick(book.id) },
        onLongClick = { actions.onBookLongClick(book.id) },
        onLongClickLabel = detailsLabel,
        modifier = modifier.padding(horizontal = 16.dp),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shapes = ListItemDefaults.shapes(),
        leadingContent = { BookCover(book.title, book.coverPath, Modifier.width(48.dp)) },
        supportingContent = {
            Column {
                book.author?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text(
                    text = if (book.isMissing) {
                        stringResource(R.string.library_book_missing)
                    } else {
                        stringResource(R.string.details_progress, (book.progression * 100).roundToInt())
                    },
                    color = if (book.isMissing) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        },
        trailingContent = { Text(lastRead, style = MaterialTheme.typography.labelMedium) }
    ) {
        Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// The same as the library's, so the screens look alike when there is nothing on them.
@Composable
private fun NothingRead(modifier: Modifier = Modifier) {
    EmptyState(
        illustration = R.drawable.ic_history,
        title = R.string.history_empty_title,
        horizontalMargin = 24.dp,
        modifier = modifier,
        body = R.string.history_empty_hint
    )
}

private fun previewBook(id: Long, title: String, openedAt: Long) = Book(
    id = id,
    uri = "content://books/$id",
    title = title,
    author = "George Eliot",
    description = null,
    publisher = null,
    language = "en",
    coverPath = null,
    fileSize = 1024,
    addedAt = 1,
    lastOpenedAt = openedAt,
    progression = 0.4f,
    locator = null,
    isFinished = false,
    isMissing = false,
    folderId = null
)

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HistoryScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        HistoryScreen(
            uiState = HistoryUiState(
                isLoading = false,
                groups = listOf(
                    HistoryGroup(
                        HistoryPeriod.Today,
                        listOf(previewBook(1, "Middlemarch", System.currentTimeMillis()))
                    ),
                    HistoryGroup(
                        HistoryPeriod.ThisWeek,
                        listOf(previewBook(2, "Persuasion", System.currentTimeMillis()))
                    )
                )
            ),
            actions = HistoryActions()
        )
    }
}

@Preview(name = "Empty")
@Composable
private fun HistoryEmptyPreview() {
    SpineboundTheme(dynamicColor = false) {
        HistoryScreen(uiState = HistoryUiState(isLoading = false), actions = HistoryActions())
    }
}
