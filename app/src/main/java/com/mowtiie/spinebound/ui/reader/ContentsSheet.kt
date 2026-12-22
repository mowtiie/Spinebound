package com.mowtiie.spinebound.ui.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.TocEntry
import com.mowtiie.spinebound.domain.model.bookmarksMatching
import com.mowtiie.spinebound.domain.model.chaptersMatching
import com.mowtiie.spinebound.domain.model.highlightsMatching
import com.mowtiie.spinebound.domain.model.reversedByLevel
import com.mowtiie.spinebound.ui.components.FilterField
import com.mowtiie.spinebound.ui.components.Tooltip
import kotlin.math.roundToInt

// Contents and bookmarks: a bottom sheet that opens at half height on compact windows, a side panel on
// wider ones.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContentsSheet(uiState: ReaderUiState, actions: ReaderActions, useSidePanel: Boolean) {
    if (useSidePanel) {
        SidePanel(uiState.isContentsOpen, actions.onContentsDismiss) {
            Tabs(uiState, actions, bottomSpace = 0.dp)
            if (uiState.isContentsOpen) {
                RemovalSnackbar(uiState.removedBookmarks, actions, Modifier.align(Alignment.BottomCenter))
                HighlightNoticeSnackbar(uiState.highlightNotice, actions, Modifier.align(Alignment.BottomCenter))
            }
        }
    } else if (uiState.isContentsOpen) {
        val sheetState = rememberModalBottomSheetState()
        val density = LocalDensity.current
        val keyboard = WindowInsets.ime.getBottom(density)
        // Typing in the search field needs the room: the keyboard would cover a half open sheet.
        LaunchedEffect(keyboard > 0) { if (keyboard > 0) sheetState.expand() }
        ModalBottomSheet(onDismissRequest = actions.onContentsDismiss, sheetState = sheetState) {
            // How far the sheet's content reaches below what can be seen, as it does while only half open, or
            // while the keyboard is up.
            var hidden by remember { mutableIntStateOf(0) }
            val navigationBar = WindowInsets.navigationBars.getBottom(density)
            val visibleHeight = LocalWindowInfo.current.containerSize.height - maxOf(navigationBar, keyboard)
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        hidden =
                            (it.positionInWindow().y.roundToInt() + it.size.height - visibleHeight).coerceAtLeast(0)
                    }
            ) {
                // Lists keep their last rows, and the empty state its middle, within what can be seen.
                Tabs(uiState, actions, bottomSpace = with(density) { hidden.toDp() })
                val snackbarModifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset { IntOffset(0, -hidden) }
                RemovalSnackbar(uiState.removedBookmarks, actions, snackbarModifier)
                HighlightNoticeSnackbar(uiState.highlightNotice, actions, snackbarModifier)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(uiState: ReaderUiState, actions: ReaderActions, bottomSpace: Dp) {
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = uiState.contentsTab.ordinal, containerColor = Color.Transparent) {
            ContentsTab.entries.forEach { tab ->
                Tab(
                    selected = tab == uiState.contentsTab,
                    onClick = { actions.onContentsTabSelect(tab) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = {
                        Text(
                            stringResource(
                                when (tab) {
                                    ContentsTab.CHAPTERS -> R.string.reader_chapters
                                    ContentsTab.BOOKMARKS -> R.string.reader_bookmarks
                                    ContentsTab.HIGHLIGHTS -> R.string.reader_highlights
                                }
                            )
                        )
                    }
                )
            }
        }
        val tab = uiState.contentsTab
        // Each tab keeps what was typed into it.
        val query = when (tab) {
            ContentsTab.CHAPTERS -> uiState.chaptersQuery
            ContentsTab.BOOKMARKS -> uiState.bookmarksQuery
            ContentsTab.HIGHLIGHTS -> uiState.highlightsQuery
        }
        val isReversed = tab in uiState.reversedContentsTabs
        // Counted before searching, so typing does not switch the button off and on.
        val count = when (tab) {
            ContentsTab.CHAPTERS -> uiState.contents.size
            ContentsTab.BOOKMARKS -> uiState.bookmarks.size
            ContentsTab.HIGHLIGHTS -> uiState.highlights.size
        }
        Row(
            modifier = Modifier.padding(horizontal = LIST_MARGIN, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterField(
                value = query,
                onValueChange = { actions.onContentsQueryChange(tab, it) },
                hint = stringResource(
                    when (tab) {
                        ContentsTab.CHAPTERS -> R.string.reader_chapters_search
                        ContentsTab.BOOKMARKS -> R.string.reader_bookmarks_search
                        ContentsTab.HIGHLIGHTS -> R.string.reader_highlights_search
                    }
                ),
                modifier = Modifier.weight(1f)
            )
            OrderToggle(isReversed, enabled = count > 1) { actions.onContentsOrderToggle(tab) }
        }
        // A new list after a flip: a kept one would follow the rows that were in view.
        key(isReversed) {
            when (tab) {
                ContentsTab.CHAPTERS -> ChapterList(
                    uiState.contents,
                    uiState.currentChapter,
                    uiState.chaptersQuery,
                    isReversed,
                    bottomSpace,
                    actions.onChapterSelected
                )

                ContentsTab.BOOKMARKS -> BookmarksList(
                    uiState.bookmarks.bookmarksMatching(uiState.bookmarksQuery).inOrder(isReversed),
                    isFiltered = uiState.bookmarksQuery.isNotBlank(),
                    bottomSpace = bottomSpace,
                    onSelected = actions.onBookmarkSelect,
                    onDelete = actions.onBookmarkDelete
                )

                ContentsTab.HIGHLIGHTS -> HighlightsList(
                    uiState.highlights.highlightsMatching(uiState.highlightsQuery).inOrder(isReversed),
                    isFiltered = uiState.highlightsQuery.isNotBlank(),
                    bottomSpace = bottomSpace,
                    onSelected = actions.onHighlightSelect,
                    onDelete = actions.onHighlightDelete
                )
            }
        }
    }
}

private fun <T> List<T>.inOrder(isReversed: Boolean): List<T> = if (isReversed) asReversed() else this

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderToggle(isReversed: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val label = stringResource(R.string.reader_order_reverse)
    val state = stringResource(if (isReversed) R.string.reader_order_last_first else R.string.reader_order_first_last)
    Tooltip(label) {
        IconToggleButton(
            checked = isReversed,
            onCheckedChange = { onToggle() },
            enabled = enabled,
            modifier = Modifier.semantics { stateDescription = state },
            colors = IconButtonDefaults.iconToggleButtonColors(
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(painterResource(R.drawable.ic_swap_vert), contentDescription = label)
        }
    }
}

// Keeps rows and their highlight off the edges of the sheet.
internal val LIST_MARGIN = 12.dp

// Between rows, so each highlight stands on its own; and above the first one, clear of the tabs.
internal val ROW_GAP = 2.dp
internal val LIST_TOP = 8.dp

internal fun listPadding(bottomSpace: Dp) = PaddingValues(top = LIST_TOP, bottom = LIST_TOP + bottomSpace)

// Material 3 for Compose has no side sheet, so this builds one.
@Composable
private fun SidePanel(isOpen: Boolean, onDismiss: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    BackHandler(enabled = isOpen, onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isOpen, enter = fadeIn(), exit = fadeOut()) {
            val close = stringResource(R.string.reader_chapters_close)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .semantics { contentDescription = close }
            )
        }
        AnimatedVisibility(
            visible = isOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 400.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large
            ) {
                Box(Modifier.safeDrawingPadding(), content = content)
            }
        }
    }
}

@Composable
private fun ChapterList(
    contents: List<TocEntry>,
    currentChapter: Int?,
    query: String,
    isReversed: Boolean,
    bottomSpace: Dp,
    onChapterSelected: (TocEntry) -> Unit
) {
    if (contents.isEmpty()) {
        Text(stringResource(R.string.reader_chapters_empty), Modifier.padding(24.dp))
        return
    }
    // Positions in the whole list, so the current chapter is still the one highlighted.
    val ordered = remember(contents, isReversed) {
        val indexed = contents.withIndex().toList()
        if (isReversed) indexed.reversedByLevel { it.value.depth } else indexed
    }
    // Starts at the current chapter, with the one before it still in view.
    val listState = rememberLazyListState(
        (ordered.indexOfFirst { it.index == currentChapter } - 1).coerceAtLeast(0)
    )
    val shown = remember(ordered, query) {
        val kept = contents.chaptersMatching(query).toSet()
        ordered.filter { it.value in kept }
    }
    if (shown.isEmpty()) {
        NoMatches(R.string.reader_chapters_no_match, bottomSpace)
        return
    }
    LazyColumn(
        state = listState,
        contentPadding = listPadding(bottomSpace),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP)
    ) {
        items(shown, key = { it.index }) { (index, entry) ->
            ListItem(
                selected = index == currentChapter,
                onClick = { onChapterSelected(entry) },
                modifier = Modifier.padding(horizontal = LIST_MARGIN),
                colors = ListItemDefaults.colors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                // Only the words are indented, so every highlight spans the same width.
                Text(entry.title, Modifier.padding(start = (entry.depth * SUB_CHAPTER_INDENT).dp))
            }
        }
    }
}

private const val SUB_CHAPTER_INDENT = 16
