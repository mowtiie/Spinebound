package com.mowtiie.spinebound.ui.history

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.FilterField
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.time.ZoneId
import kotlin.math.roundToInt

// The books that have been read, the latest first, grouped by when. Tap to carry on reading.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(uiState: HistoryUiState, actions: HistoryActions, modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var isSearching by rememberSaveable { mutableStateOf(uiState.query.isNotEmpty()) }
    val closeSearch = {
        isSearching = false
        actions.onQueryChanged("")
    }
    BackHandler(enabled = isSearching, onBack = closeSearch)
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    if (isSearching) {
                        SearchTitle(uiState.query, actions.onQueryChanged)
                    } else {
                        AppBarTitle(stringResource(R.string.nav_history))
                    }
                },
                navigationIcon = {
                    if (isSearching) {
                        TooltipIconButton(
                            R.drawable.ic_arrow_back,
                            stringResource(R.string.bookmarks_search_close),
                            onClick = closeSearch
                        )
                    } else {
                        actions.onMenuClick?.let {
                            TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = it)
                        }
                    }
                },
                actions = {
                    if (!isSearching && uiState.hasHistory) {
                        TooltipIconButton(
                            R.drawable.ic_search,
                            stringResource(R.string.history_search),
                            onClick = { isSearching = true }
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> Unit

            uiState.isEmpty -> NothingRead(Modifier.padding(innerPadding))

            uiState.groups.isEmpty() -> NoMatches(Modifier.padding(innerPadding))

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                uiState.groups.forEach { group ->
                    stickyHeader(key = group.period.toString()) { PeriodHeader(group.period) }
                    items(group.books, key = { it.id }) { book ->
                        HistoryRow(book, group.period, actions, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTitle(query: String, onQueryChanged: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    // Not again after a rotation, which would bring the keyboard back for a search already under way.
    LaunchedEffect(Unit) { if (query.isEmpty()) focusRequester.requestFocus() }
    FilterField(
        value = query,
        onValueChange = onQueryChanged,
        hint = stringResource(R.string.history_search_hint),
        modifier = Modifier.focusRequester(focusRequester)
    )
}

@Composable
private fun NoMatches(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.bookmarks_no_match_books),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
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

@Composable
private fun NothingRead(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_history),
            contentDescription = null,
            modifier = Modifier.padding(bottom = 8.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(stringResource(R.string.history_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.history_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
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
