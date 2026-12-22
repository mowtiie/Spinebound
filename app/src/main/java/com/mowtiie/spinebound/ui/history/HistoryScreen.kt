@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.history

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.BookSearchResults
import com.mowtiie.spinebound.ui.components.EmptyState
import com.mowtiie.spinebound.ui.components.SearchHint
import com.mowtiie.spinebound.ui.components.SearchPanel
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.components.isAtLeastMedium
import com.mowtiie.spinebound.ui.components.onRightClick
import com.mowtiie.spinebound.ui.components.screenMargin
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.time.ZoneId
import kotlin.math.roundToInt

// The books that have been read, the latest first, grouped by when. Tap to carry on reading.
private val TWO_COLUMN_WIDTH = 720.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(uiState: HistoryUiState, actions: HistoryActions, modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isSortOpen by rememberSaveable { mutableStateOf(false) }
    val isWide = isAtLeastExpanded()
    val searchText = rememberTextFieldState()
    LaunchedEffect(searchText) {
        snapshotFlow { searchText.text.toString() }.collect(actions.onQueryChanged)
    }
    val isAtLeastMedium = isAtLeastMedium()
    Box(modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                LargeFlexibleTopAppBar(
                    title = { AppBarTitle(stringResource(R.string.nav_history)) },
                    subtitle = if (uiState.hasHistory) {
                        { Text(pluralStringResource(R.plurals.history_subtitle, uiState.bookCount, uiState.bookCount)) }
                    } else {
                        null
                    },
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
                            Box {
                                TooltipIconButton(
                                    R.drawable.ic_sort,
                                    stringResource(R.string.history_sort),
                                    onClick = { isSortOpen = true }
                                )
                                HistorySortMenu(
                                    isOpen = isSortOpen && isWide,
                                    sort = uiState.sort,
                                    direction = uiState.sortDirection,
                                    onSortSelect = actions.onSortSelected,
                                    onDirectionSelect = actions.onSortDirectionSelected,
                                    onDismiss = { isSortOpen = false }
                                )
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior
                )
            }
        ) { innerPadding ->
            when {
                uiState.isLoading -> Unit
                uiState.isEmpty -> NothingRead(Modifier.padding(innerPadding))
                else -> HistoryList(uiState, actions, Modifier.fillMaxSize().padding(innerPadding))
            }
        }
        if (isSortOpen && !isWide) {
            HistorySortSheet(
                sort = uiState.sort,
                direction = uiState.sortDirection,
                horizontalMargin = screenMargin(),
                onSortSelect = actions.onSortSelected,
                onDirectionSelect = actions.onSortDirectionSelected,
                onDismiss = { isSortOpen = false }
            )
        }
        if (isSearchOpen) {
            SearchPanel(
                textFieldState = searchText,
                placeholder = stringResource(R.string.history_search_hint),
                isDocked = isAtLeastMedium,
                horizontalMargin = screenMargin(),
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

// Read across, then down, where there is room for two.
@Composable
private fun HistoryList(uiState: HistoryUiState, actions: HistoryActions, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val columns = if (maxWidth >= TWO_COLUMN_WIDTH) 2 else 1
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // A list with no period header to start it needs room above its first row.
            contentPadding = PaddingValues(
                top = if (uiState.sort == HistorySort.LAST_READ) 0.dp else 8.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            uiState.groups.forEach { group ->
                stickyHeader(key = group.period.toString()) { PeriodHeader(group.period) }
                items(group.books.chunked(columns), key = { it.first().id }) { books ->
                    HistoryRowLine(columns, books.size, Modifier.animateItem()) { index ->
                        HistoryRow(books[index], group.period, actions)
                    }
                }
            }
            items(uiState.entries.chunked(columns), key = { it.first().book.id }) { entries ->
                HistoryRowLine(columns, entries.size, Modifier.animateItem()) { index ->
                    HistoryRow(entries[index].book, entries[index].period, actions)
                }
            }
        }
    }
}

@Composable
private fun HistoryRowLine(columns: Int, count: Int, modifier: Modifier = Modifier, row: @Composable (Int) -> Unit) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(columns) { index ->
            Box(Modifier.weight(1f)) { if (index < count) row(index) }
        }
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
private fun HistoryRow(book: Book, period: HistoryPeriod, actions: HistoryActions) {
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
        modifier = Modifier.onRightClick { actions.onBookLongClick(book.id) },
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
@Preview(name = "Wide", widthDp = 1000, heightDp = 600)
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
