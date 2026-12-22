@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.notebook

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LeadingIconTab
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.BookCover
import com.mowtiie.spinebound.ui.components.EmptyState
import com.mowtiie.spinebound.ui.components.FixedPane
import com.mowtiie.spinebound.ui.components.MenuHeading
import com.mowtiie.spinebound.ui.components.SortItem
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.TwoPanes
import com.mowtiie.spinebound.ui.components.capWidth
import com.mowtiie.spinebound.ui.components.hasRoomForTwoPanes
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.components.isAtLeastMedium
import com.mowtiie.spinebound.ui.components.screenMargin
import com.mowtiie.spinebound.ui.reader.BookmarkRow
import com.mowtiie.spinebound.ui.reader.HighlightRow
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

// Space above the first row and below the last one.
private val TABS_MAX_WIDTH = 600.dp
private val LIST_TOP_PADDING = 8.dp
private val LIST_BOTTOM_PADDING = 16.dp

// The books with something marked, and under each its marks of the kind the tab chose. A book's marks replace the
// list on narrow windows and sit beside it on wide ones. Tapping a mark opens the book at that page.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookScreen(uiState: NotebookUiState, actions: NotebookActions, modifier: Modifier = Modifier) {
    val isWide = hasRoomForTwoPanes()
    val selected = uiState.selectedBook
    // On narrow windows the marks of the book chosen are the whole page.
    val isBookPage = !isWide && selected != null
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    val searchText = rememberTextFieldState()
    LaunchedEffect(searchText) {
        snapshotFlow { searchText.text.toString() }.collect(actions.onQueryChanged)
    }
    val isAtLeastMedium = isAtLeastMedium()
    // A book's page keeps the small bar, with the book's title already in it.
    val scrollBehavior = if (isBookPage) {
        TopAppBarDefaults.pinnedScrollBehavior()
    } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    UndoSnackbar(uiState.removed, snackbarHostState, actions)
    NotesSavedSnackbar(uiState.areNotesSaved, snackbarHostState, actions.onNotesNoticeShown)
    // The bar stays the color of the page: the tabs under it would otherwise be the only part to lift.
    val barColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surface,
        scrolledContainerColor = MaterialTheme.colorScheme.surface
    )
    BackHandler(enabled = isBookPage, onBack = actions.onBackToBooks)

    Box(modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                val navigationIcon: @Composable () -> Unit = {
                    if (isBookPage) {
                        TooltipIconButton(
                            R.drawable.ic_arrow_back,
                            stringResource(R.string.navigate_back),
                            onClick = actions.onBackToBooks
                        )
                    } else {
                        actions.onMenuClick?.let {
                            TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = it)
                        }
                    }
                }
                val barActions: @Composable RowScope.() -> Unit = {
                    if (!uiState.isLoading && uiState.hasBookmarks) {
                        TooltipIconButton(
                            R.drawable.ic_search,
                            stringResource(R.string.notebook_search),
                            onClick = { isSearchOpen = true }
                        )
                        SortMenu(
                            showsBooks = !isBookPage,
                            showsBookmarks = selected != null,
                            uiState = uiState,
                            actions = actions
                        )
                        // Only for a book that is open.
                        if (selected != null) NotesMenu(uiState.hasNotesToExport, actions)
                    }
                }
                if (isBookPage) {
                    TopAppBar(
                        title = { AppBarTitle(selected.title) },
                        navigationIcon = navigationIcon,
                        actions = barActions,
                        colors = barColors,
                        scrollBehavior = scrollBehavior
                    )
                } else {
                    LargeFlexibleTopAppBar(
                        title = { AppBarTitle(stringResource(R.string.nav_notebook)) },
                        subtitle = if (!uiState.isLoading && uiState.hasBookmarks) {
                            {
                                Text(
                                    pluralStringResource(
                                        R.plurals.notebook_subtitle,
                                        uiState.books.size,
                                        uiState.books.size
                                    )
                                )
                            }
                        } else {
                            null
                        },
                        navigationIcon = navigationIcon,
                        actions = barActions,
                        colors = barColors,
                        scrollBehavior = scrollBehavior
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).fillMaxSize()) {
                if (!uiState.isLoading && uiState.hasBookmarks) {
                    NotebookTabs(uiState.tab, actions.onTabSelected)
                }
                Box(Modifier.weight(1f)) {
                    when {
                        uiState.isLoading -> Unit

                        uiState.isEmpty -> NothingMarked()

                        isWide -> TwoPanes(
                            // The right side says what it is for until a book is chosen.
                            hasDetail = selected != null || uiState.books.isNotEmpty(),
                            fixed = FixedPane.LIST,
                            list = { BookList(uiState, actions, isSelectable = true) },
                            detail = {
                                if (selected == null) {
                                    NoBookChosen(uiState.tab)
                                } else {
                                    BookmarkPage(uiState, actions, showsHeader = true)
                                }
                            }
                        )

                        selected != null -> BookmarkPage(uiState, actions, showsHeader = false)

                        else -> BookList(uiState, actions, isSelectable = false)
                    }
                }
            }
        }
        if (isSearchOpen) {
            NotebookSearch(
                uiState = uiState,
                actions = actions,
                textFieldState = searchText,
                isDocked = isAtLeastMedium,
                horizontalMargin = screenMargin(),
                onClose = { isSearchOpen = false }
            )
        }
    }
}

// Under the app bar. The tab chosen has the filled icon.
@Composable
private fun NotebookTabs(selected: NotebookTab, onSelect: (NotebookTab) -> Unit) {
    // Spread across a wide window the tabs would be far apart, so there they are short and close together.
    val isWide = isAtLeastExpanded()
    PrimaryTabRow(
        selectedTabIndex = selected.ordinal,
        modifier = if (isWide) Modifier.capWidth(TABS_MAX_WIDTH) else Modifier,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        NotebookTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val onClick = { onSelect(tab) }
            val label: @Composable () -> Unit = { Text(stringResource(tab.label())) }
            val icon: @Composable () -> Unit = {
                Icon(
                    painter = painterResource(if (isSelected) tab.filledIcon() else tab.icon()),
                    contentDescription = null
                )
            }
            if (isWide) {
                LeadingIconTab(
                    selected = isSelected,
                    onClick = onClick,
                    text = label,
                    icon = icon,
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Tab(
                    selected = isSelected,
                    onClick = onClick,
                    text = label,
                    icon = icon,
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NoBookChosen(tab: NotebookTab) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(
                when (tab) {
                    NotebookTab.BOOKMARKS -> R.string.notebook_choose_bookmarks
                    NotebookTab.HIGHLIGHTS -> R.string.notebook_choose_highlights
                    NotebookTab.NOTES -> R.string.notebook_choose_notes
                }
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private fun NotebookTab.label(): Int = when (this) {
    NotebookTab.BOOKMARKS -> R.string.notebook_tab_bookmarks
    NotebookTab.HIGHLIGHTS -> R.string.notebook_tab_highlights
    NotebookTab.NOTES -> R.string.notebook_tab_notes
}

private fun NotebookTab.icon(): Int = when (this) {
    NotebookTab.BOOKMARKS -> R.drawable.ic_bookmark
    NotebookTab.HIGHLIGHTS -> R.drawable.ic_ink_highlighter
    NotebookTab.NOTES -> R.drawable.ic_sticky_note_2
}

private fun NotebookTab.filledIcon(): Int = when (this) {
    NotebookTab.BOOKMARKS -> R.drawable.ic_bookmark_filled
    NotebookTab.HIGHLIGHTS -> R.drawable.ic_ink_highlighter_filled
    NotebookTab.NOTES -> R.drawable.ic_sticky_note_2_filled
}

// What the sort menu offers follows what is on the page: the books, a book's bookmarks, or both side by side.
@Composable
private fun SortMenu(showsBooks: Boolean, showsBookmarks: Boolean, uiState: NotebookUiState, actions: NotebookActions) {
    var isOpen by remember { mutableStateOf(false) }
    TooltipIconButton(R.drawable.ic_sort, stringResource(R.string.notebook_sort), onClick = { isOpen = true })
    DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
        val showsBoth = showsBooks && showsBookmarks
        if (showsBooks) {
            if (showsBoth) MenuHeading(R.string.notebook_sort_books)
            BookmarkBookSort.entries.forEach { sort ->
                SortItem(stringResource(sort.label()), sort == uiState.bookSort) {
                    isOpen = false
                    actions.onBookSortSelected(sort)
                }
            }
        }
        if (showsBookmarks) {
            if (showsBoth) MenuHeading(R.string.notebook_sort_bookmarks)
            BookmarkSort.entries.forEach { sort ->
                SortItem(stringResource(sort.label()), sort == uiState.bookmarkSort) {
                    isOpen = false
                    actions.onBookmarkSortSelected(sort)
                }
            }
        }
    }
}

@Composable
private fun NotesMenu(isExportable: Boolean, actions: NotebookActions) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            R.drawable.ic_more_vert,
            stringResource(R.string.library_more),
            onClick = { isOpen = true }
        )
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            MenuHeading(R.string.notebook_export_notes)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_highlight_share)) },
                onClick = {
                    isOpen = false
                    actions.onShareNotes()
                },
                enabled = isExportable,
                leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.notebook_save_markdown)) },
                onClick = {
                    isOpen = false
                    actions.onSaveNotes()
                },
                enabled = isExportable,
                leadingIcon = { Icon(painterResource(R.drawable.ic_draft_filled), contentDescription = null) }
            )
        }
    }
}

@Composable
private fun NotesSavedSnackbar(isSaved: Boolean?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(isSaved) {
        if (isSaved == null) return@LaunchedEffect
        val message = if (isSaved) R.string.notebook_notes_saved else R.string.notebook_notes_save_failed
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

private fun BookmarkBookSort.label(): Int = when (this) {
    BookmarkBookSort.RECENT -> R.string.notebook_sort_recent
    BookmarkBookSort.TITLE -> R.string.notebook_sort_title
    BookmarkBookSort.AUTHOR -> R.string.notebook_sort_author
    BookmarkBookSort.MOST -> R.string.notebook_sort_most
}

private fun BookmarkSort.label(): Int = when (this) {
    BookmarkSort.READING_ORDER -> R.string.notebook_sort_reading_order
    BookmarkSort.NEWEST -> R.string.notebook_sort_newest
    BookmarkSort.OLDEST -> R.string.notebook_sort_oldest
}

@Composable
private fun BookList(
    uiState: NotebookUiState,
    actions: NotebookActions,
    isSelectable: Boolean,
    modifier: Modifier = Modifier
) {
    if (uiState.books.isEmpty()) {
        TabEmpty(uiState.tab, modifier)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // Room above the first row, which would otherwise touch the tabs, and below the last.
        contentPadding = PaddingValues(top = LIST_TOP_PADDING, bottom = LIST_BOTTOM_PADDING),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(uiState.books, key = { it.book.id }) { group ->
            val book = group.book
            // Marked as the open one only where its bookmarks are beside the list.
            val isOpen = isSelectable && uiState.selectedBook?.id == book.id
            ListItem(
                selected = isOpen,
                onClick = { actions.onBookSelected(book.id) },
                modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                colors = ListItemDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                leadingContent = { BookCover(book.title, book.coverPath, Modifier.width(40.dp)) },
                supportingContent = {
                    Column {
                        if (book.isMissing) {
                            Text(stringResource(R.string.library_book_missing), color = MaterialTheme.colorScheme.error)
                        } else {
                            book.author?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        Text(group.countText(uiState.tab))
                    }
                }
            ) {
                Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// How many of the tab's kind the book has: "3 bookmarks", "5 highlights" or "4 notes".
@Composable
private fun BookBookmarks.countText(tab: NotebookTab): String = when (tab) {
    NotebookTab.BOOKMARKS -> pluralStringResource(R.plurals.notebook_count, bookmarks.size, bookmarks.size)

    NotebookTab.HIGHLIGHTS -> pluralStringResource(R.plurals.highlights_count, highlights.size, highlights.size)

    NotebookTab.NOTES -> {
        val count = bookmarks.size + highlights.size
        pluralStringResource(R.plurals.notebook_notes_count, count, count)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkPage(
    uiState: NotebookUiState,
    actions: NotebookActions,
    showsHeader: Boolean,
    modifier: Modifier = Modifier
) {
    val book = uiState.selectedBook ?: return
    // The book may have none of the tab's kind, which another tab would show.
    if (uiState.selectedBookmarks.isEmpty() && uiState.selectedHighlights.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            if (showsHeader) BookHeader(book)
            TabEmpty(uiState.tab, Modifier.weight(1f))
        }
        return
    }
    // Two kinds meet only on the notes tab, where they need their headings.
    val showsHeadings = uiState.tab == NotebookTab.NOTES
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // Room above the first row, which would otherwise touch the tabs, and below the last.
        contentPadding = PaddingValues(top = LIST_TOP_PADDING, bottom = LIST_BOTTOM_PADDING),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (showsHeader) item(key = "header") { BookHeader(book) }
        if (showsHeadings && uiState.selectedBookmarks.isNotEmpty()) {
            item(key = "bookmarks-heading") { SectionHeading(R.string.notebook_tab_bookmarks) }
        }
        items(uiState.selectedBookmarks, key = { "b${it.id}" }) { bookmark ->
            BookmarkRow(
                bookmark = bookmark,
                onSelected = {
                    // A missing file cannot be read; its details say how to find it.
                    if (book.isMissing) actions.onMissingBookClick(book.id) else actions.onBookmarkClick(book.id, it.id)
                },
                onDelete = actions.onDelete,
                modifier = Modifier.animateItem()
            )
        }
        if (showsHeadings && uiState.selectedHighlights.isNotEmpty()) {
            item(key = "highlights-heading") { SectionHeading(R.string.notebook_tab_highlights) }
        }
        items(uiState.selectedHighlights, key = { "h${it.id}" }) { highlight ->
            HighlightRow(
                highlight = highlight,
                onSelected = {
                    if (book.isMissing) {
                        actions.onMissingBookClick(
                            book.id
                        )
                    } else {
                        actions.onHighlightClick(book.id, it.id)
                    }
                },
                onDelete = actions.onDeleteHighlight,
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun SectionHeading(title: Int) {
    Text(
        text = stringResource(title),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun BookHeader(book: Book) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(book.title, book.coverPath, Modifier.width(32.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val line = if (book.isMissing) stringResource(R.string.library_book_missing) else book.author
            line?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (book.isMissing) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// A tab with nothing of its kind says what is missing and how to add one.
@Composable
private fun TabEmpty(tab: NotebookTab, modifier: Modifier = Modifier) {
    val (icon, title, body) = when (tab) {
        NotebookTab.BOOKMARKS -> Triple(
            R.drawable.ic_bookmark,
            R.string.reader_bookmarks_empty,
            R.string.reader_bookmarks_empty_hint
        )

        NotebookTab.HIGHLIGHTS -> Triple(
            R.drawable.ic_ink_highlighter,
            R.string.reader_highlights_empty,
            R.string.reader_highlights_empty_hint
        )

        NotebookTab.NOTES -> Triple(
            R.drawable.ic_sticky_note_2,
            R.string.notebook_notes_empty,
            R.string.notebook_notes_empty_hint
        )
    }
    EmptyState(illustration = icon, title = title, horizontalMargin = 24.dp, modifier = modifier, body = body)
}

// The same as the library's, so the screens look alike when there is nothing on them.
@Composable
private fun NothingMarked(modifier: Modifier = Modifier) {
    EmptyState(
        illustration = R.drawable.ic_edit_note,
        title = R.string.notebook_empty_title,
        horizontalMargin = 24.dp,
        modifier = modifier.imePadding(),
        body = R.string.notebook_empty_hint
    )
}

@Composable
private fun UndoSnackbar(removed: RemovedMarks, hostState: SnackbarHostState, actions: NotebookActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(removed) {
        if (removed.count == 0) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getQuantityString(R.plurals.notebook_items_removed, removed.count, removed.count),
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        when (result) {
            SnackbarResult.ActionPerformed -> currentActions.onUndo(removed)
            SnackbarResult.Dismissed -> currentActions.onUndoExpired(removed)
        }
    }
}

private val PREVIEW_BOOK = Book(
    id = 1,
    uri = "content://books/1",
    title = "Middlemarch",
    author = "George Eliot",
    description = null,
    publisher = null,
    language = "en",
    coverPath = null,
    fileSize = 1024,
    addedAt = 1,
    lastOpenedAt = 5,
    progression = 0.4f,
    locator = null,
    isFinished = false,
    isMissing = false,
    folderId = null
)

private fun previewBookmark(id: Long, progression: Float) = Bookmark(
    id = id,
    bookId = 1,
    locator = checkNotNull(
        Locator.fromJSON(JSONObject("""{"href":"chapter1.xhtml","type":"application/xhtml+xml"}"""))
    ),
    chapterTitle = "Chapter $id",
    snippet = "Miss Brooke had that kind of beauty which seems to be thrown into relief by poor dress.",
    progression = progression,
    createdAt = id,
    note = if (id == 1L) "Come back to this" else null
)

@Preview(name = "Books light")
@Preview(name = "Books dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NotebookBooksPreview() {
    SpineboundTheme(dynamicColor = false) {
        val bookmarks = listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))
        NotebookScreen(
            uiState = NotebookUiState(
                isLoading = false,
                hasBookmarks = true,
                books = listOf(
                    BookBookmarks(PREVIEW_BOOK, bookmarks),
                    BookBookmarks(PREVIEW_BOOK.copy(id = 2, title = "Persuasion"), bookmarks.take(1))
                )
            ),
            actions = NotebookActions()
        )
    }
}

@Preview(name = "A book")
@Composable
private fun NotebookBookPreview() {
    SpineboundTheme(dynamicColor = false) {
        val bookmarks = listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))
        NotebookScreen(
            uiState = NotebookUiState(
                isLoading = false,
                hasBookmarks = true,
                books = listOf(BookBookmarks(PREVIEW_BOOK, bookmarks)),
                selectedBook = PREVIEW_BOOK,
                selectedBookmarks = bookmarks
            ),
            actions = NotebookActions()
        )
    }
}

@Preview(name = "Wide", widthDp = 1300, heightDp = 700)
@Composable
private fun NotebookWidePreview() {
    SpineboundTheme(dynamicColor = false) {
        val bookmarks = listOf(previewBookmark(1, 0.1f), previewBookmark(2, 0.5f))
        NotebookScreen(
            uiState = NotebookUiState(
                isLoading = false,
                hasBookmarks = true,
                books = listOf(BookBookmarks(PREVIEW_BOOK, bookmarks)),
                selectedBook = PREVIEW_BOOK,
                selectedBookmarks = bookmarks
            ),
            actions = NotebookActions()
        )
    }
}

@Preview(name = "Empty")
@Composable
private fun NotebookEmptyPreview() {
    SpineboundTheme(dynamicColor = false) {
        NotebookScreen(uiState = NotebookUiState(isLoading = false), actions = NotebookActions())
    }
}
