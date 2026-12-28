@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.library

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AppBarRow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.EmptyState
import com.mowtiie.spinebound.ui.components.NavigationKind
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.isAtLeastMedium
import com.mowtiie.spinebound.ui.components.message
import com.mowtiie.spinebound.ui.components.navigationKind
import com.mowtiie.spinebound.ui.components.screenMargin
import com.mowtiie.spinebound.ui.components.toast
import com.mowtiie.spinebound.ui.components.windowSize
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlinx.coroutines.launch

// Movement smaller than this, in pixels, is not taken as scrolling.
private const val SCROLL_SLOP = 1f

// What the selection bar shows before the rest goes into its menu: Favorite, with the menu itself as the last, and
// Details before it while one book is selected.
private const val BAR_ITEMS = 2
private const val DETAILS_BAR_ITEMS = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    // Opens the navigation drawer; null while the drawer is always open.
    onMenuClick: (() -> Unit)? = null,
    opensBeside: Boolean = false,
    isScreenReaderOn: Boolean = false,
    openBookId: Long? = null
) {
    val isAtLeastMedium = isAtLeastMedium()
    val horizontalMargin = screenMargin()
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isAddMenuOpen by rememberSaveable { mutableStateOf(false) }
    val hasRail = navigationKind(windowSize()) != NavigationKind.MODAL_DRAWER
    var isFilterSheetOpen by rememberSaveable { mutableStateOf(false) }
    var isRatingOpen by rememberSaveable { mutableStateOf(false) }
    var isStatusOpen by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    // Messages sit at the bottom, under the add button, which moves up out of their way while one shows.
    var snackbarHeight by remember { mutableIntStateOf(0) }
    val fabLift by animateDpAsState(
        targetValue = with(LocalDensity.current) { snackbarHeight.toDp() },
        label = "fabLift"
    )
    val searchText = rememberTextFieldState()
    // Tints the top bar once the books are scrolled under it.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // The add button makes way while the reader moves down the list, and returns on the way back up.
    var isFabHidden by remember { mutableStateOf(false) }
    val hidesFabOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -SCROLL_SLOP) isFabHidden = true
                if (consumed.y > SCROLL_SLOP) isFabHidden = false
                return Offset.Zero
            }
        }
    }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val isGrid = uiState.layout.isGrid
    val scrolled: ScrollableState = if (isGrid) gridState else listState
    // More than a screen down, so that getting back up by hand takes some doing.
    val isFarDown by remember(isGrid) {
        derivedStateOf {
            if (isGrid) {
                gridState.firstVisibleItemIndex >= gridState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            } else {
                listState.firstVisibleItemIndex >= listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            }
        }
    }
    val scope = rememberCoroutineScope()
    val scrollToTop: () -> Unit = {
        scope.launch {
            // From far down, most of the way is skipped, so that the rest does not take long.
            if (isGrid) {
                val screen = gridState.layoutInfo.visibleItemsInfo.size
                if (gridState.firstVisibleItemIndex > screen) gridState.scrollToItem(screen)
                gridState.animateScrollToItem(0)
            } else {
                val screen = listState.layoutInfo.visibleItemsInfo.size
                if (listState.firstVisibleItemIndex > screen) listState.scrollToItem(screen)
                listState.animateScrollToItem(0)
            }
        }
    }
    // A change of layout, width or books can put the list at its top, or leave nothing to scroll, with no
    // movement to say so. That would strand the button hidden and the bar tinted.
    LaunchedEffect(scrolled) {
        snapshotFlow { scrolled.canScrollBackward }.collect { isBelowTop ->
            if (!isBelowTop) {
                isFabHidden = false
                scrollBehavior.state.contentOffset = 0f
            }
        }
    }
    // Pulling the list down to refresh moves the bar's offset though nothing is scrolled under it.
    LaunchedEffect(scrolled) {
        snapshotFlow { !scrolled.canScrollBackward && scrollBehavior.state.contentOffset != 0f }.collect { isStranded ->
            if (isStranded) scrollBehavior.state.contentOffset = 0f
        }
    }

    LaunchedEffect(searchText) {
        snapshotFlow { searchText.text.toString() }.collect(actions.onQueryChanged)
    }
    // A row added above the books leaves a list that was at its top on the first book, which hides the row.
    val hasContinueReading = uiState.continueReading.isNotEmpty()
    LaunchedEffect(hasContinueReading) {
        if (!hasContinueReading) return@LaunchedEffect
        if (isGrid) {
            if (gridState.firstVisibleItemIndex <= 1 && gridState.firstVisibleItemScrollOffset == 0) {
                gridState.scrollToItem(0)
            }
        } else if (listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) {
            listState.scrollToItem(0)
        }
    }
    UndoRemovalSnackbar(uiState.removedIds, snackbarHostState, actions)
    UndoResetSnackbar(uiState.resetStates, snackbarHostState, actions)
    ImportSummarySnackbar(uiState.importState.summary, snackbarHostState, actions.onImportSummaryShown)
    UpToDateToast(uiState.isUpToDate, actions.onUpToDateShown)
    BackHandler(enabled = uiState.isSelecting, onBack = actions.onSelectionCleared)

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .nestedScroll(hidesFabOnScroll),
            topBar = {
                // The line is laid over the bar's lower edge, so the books do not move while it shows.
                Box {
                    if (uiState.isSelecting) {
                        SelectionTopBar(
                            count = uiState.selectedIds.size,
                            isFavorite = uiState.isSelectionFavorite,
                            isAllSelected = uiState.isAllSelected,
                            actions = actions,
                            onRateClick = { isRatingOpen = true },
                            onStatusClick = { isStatusOpen = true },
                            scrollBehavior = scrollBehavior
                        )
                    } else {
                        LibraryTopBar(
                            progress = uiState.importState.progress,
                            hasFilters = uiState.isAnyFilterOn,
                            onFilterClick = { isFilterSheetOpen = true },
                            onSearchClick = { isSearchOpen = true },
                            onMenuClick = onMenuClick,
                            scrollBehavior = scrollBehavior
                        )
                    }
                    uiState.importState.progress?.let { ImportProgressLine(it, Modifier.align(Alignment.BottomCenter)) }
                }
            },
            floatingActionButton = {
                if (!uiState.isSelecting && !uiState.isLoading) {
                    // Beside a rail, the rail holds the add button. The menu brings its own 16dp margin on top of the
                    // Scaffold's.
                    val inset = when {
                        hasRail -> 0.dp
                        isAtLeastMedium -> 8.dp
                        else -> 16.dp
                    }
                    Column(
                        modifier = Modifier.offset(x = inset, y = inset - fabLift),
                        horizontalAlignment = Alignment.End
                    ) {
                        BackToTopButton(
                            visible = isFarDown && !isAddMenuOpen && (!isFabHidden || isScreenReaderOn),
                            onClick = scrollToTop,
                            // In line with the add button, inside the menu's margin.
                            modifier = if (hasRail) Modifier else Modifier.padding(end = 12.dp, bottom = 12.dp)
                        )
                        if (!hasRail) {
                            AddBooksMenu(
                                expanded = isAddMenuOpen,
                                onExpandedChange = { isAddMenuOpen = it },
                                onAddFilesClick = actions.onAddFilesClick,
                                onAddFolderClick = actions.onAddFolderClick,
                                // With a screen reader it stays, since it is the only way to add books.
                                isButtonVisible = !isFabHidden || isAddMenuOpen || isScreenReaderOn
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LibraryContent(
                    uiState = uiState,
                    actions = actions,
                    horizontalMargin = horizontalMargin,
                    isAtLeastMedium = isAtLeastMedium,
                    gridState = gridState,
                    listState = listState,
                    openBookId = openBookId
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .onSizeChanged { snackbarHeight = it.height }
        )

        if (isRatingOpen) {
            RatingDialog(
                count = uiState.selectedIds.size,
                onSave = {
                    isRatingOpen = false
                    actions.onRateSelected(it)
                },
                onDismiss = { isRatingOpen = false }
            )
        }
        if (isStatusOpen) {
            StatusDialog(
                onApply = {
                    isStatusOpen = false
                    actions.onStatusSelected(it)
                },
                onDismiss = { isStatusOpen = false }
            )
        }

        if (isFilterSheetOpen) {
            LibraryFilterSheet(
                available = uiState.availableFilters,
                filters = uiState.libraryFilters,
                isFavoritesOnly = uiState.libraryFavoritesOnly,
                sort = uiState.sort,
                sortDirection = uiState.sortDirection,
                layout = uiState.layout,
                progressStyle = uiState.progressStyle,
                progressOnlyReading = uiState.progressOnlyReading,
                groupLevel = uiState.groupLevel,
                groupValues = uiState.groupValues,
                horizontalMargin = horizontalMargin,
                onGroupFieldSelect = actions.onGroupFieldSelected,
                onGroupValueSelect = actions.onGroupValueSelected,
                onFilterToggle = actions.onFilterToggled,
                onFavoritesToggle = actions.onFavoritesFilterToggled,
                onFiltersClear = actions.onFiltersCleared,
                onSortSelect = actions.onSortSelected,
                onSortDirectionSelect = actions.onSortDirectionSelected,
                onLayoutSelect = actions.onLayoutSelected,
                onProgressStyleSelect = actions.onProgressStyleSelected,
                onProgressOnlyReadingChange = actions.onProgressOnlyReadingChanged,
                onDismiss = { isFilterSheetOpen = false }
            )
        }

        if (isSearchOpen) {
            LibrarySearch(
                textFieldState = searchText,
                results = uiState.searchResults,
                isDocked = isAtLeastMedium,
                horizontalMargin = horizontalMargin,
                onResultClick = {
                    // The book opens beside the search, which would otherwise stay on top of it.
                    if (opensBeside) isSearchOpen = false
                    actions.onBookClick(it)
                },
                onClose = { isSearchOpen = false }
            )
        }
    }
}

@Composable
private fun LibraryContent(
    uiState: LibraryUiState,
    actions: LibraryActions,
    horizontalMargin: Dp,
    isAtLeastMedium: Boolean,
    gridState: LazyGridState,
    listState: LazyListState,
    openBookId: Long?
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = actions.onRefresh,
        modifier = Modifier.fillMaxSize(),
        state = pullState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullState,
                isRefreshing = uiState.isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
        if (uiState.isEmpty) {
            EmptyState(
                illustration = R.drawable.ic_empty_shelf,
                title = R.string.library_empty_title,
                horizontalMargin = horizontalMargin
            )
        } else if (!uiState.isLoading) {
            if (uiState.isFilteredOut) {
                EmptyState(
                    illustration = R.drawable.ic_filter_alt,
                    title = R.string.library_filtered_empty,
                    horizontalMargin = horizontalMargin,
                    action = {
                        TextButton(onClick = actions.onFiltersCleared) {
                            Text(stringResource(R.string.library_filter_clear))
                        }
                    }
                )
                return@PullToRefreshBox
            }
            val onClick: (Long) -> Unit = { id ->
                if (uiState.isSelecting) actions.onSelectionToggled(id) else actions.onBookClick(id)
            }
            when (uiState.layout) {
                LibraryLayout.GRID, LibraryLayout.COVERS -> BookGrid(
                    entries = uiState.shelf,
                    selectedIds = uiState.selectedIds,
                    horizontalMargin = horizontalMargin,
                    onClick = onClick,
                    onLongClick = actions.onSelectionToggled,
                    isCoversOnly = uiState.layout == LibraryLayout.COVERS,
                    progressStyle = uiState.progressStyle,
                    progressOnlyReading = uiState.progressOnlyReading,
                    isAtLeastMedium = isAtLeastMedium,
                    continueReading = uiState.continueReading,
                    state = gridState,
                    openBookId = openBookId
                )

                LibraryLayout.LIST, LibraryLayout.DETAILS -> BookList(
                    entries = uiState.shelf,
                    selectedIds = uiState.selectedIds,
                    horizontalMargin = horizontalMargin,
                    onClick = onClick,
                    onLongClick = actions.onSelectionToggled,
                    isDetailed = uiState.layout == LibraryLayout.DETAILS,
                    continueReading = uiState.continueReading,
                    state = listState,
                    openBookId = openBookId
                )
            }
        }
    }
}

// One book has no count to show, so its line just runs; several fill as they are read.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportProgressLine(progress: ImportProgress, modifier: Modifier = Modifier) {
    if (progress.total <= 1) {
        LinearWavyProgressIndicator(modifier = modifier.fillMaxWidth(), trackColor = LocalProgressTrack.current)
    } else {
        LinearWavyProgressIndicator(
            progress = { progress.done.toFloat() / progress.total },
            modifier = modifier.fillMaxWidth(),
            trackColor = LocalProgressTrack.current
        )
    }
}

@Composable
private fun importSubtitle(progress: ImportProgress): String = when {
    progress.isLooking -> stringResource(R.string.library_looking)

    progress.total == 1 -> stringResource(R.string.library_importing)

    else -> pluralStringResource(
        R.plurals.library_importing_progress,
        progress.total,
        progress.current,
        progress.total
    )
}

// Where Material puts a title that has no button before it.
private val APP_BAR_TITLE_INSET = 16.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryTopBar(
    progress: ImportProgress?,
    hasFilters: Boolean,
    onFilterClick: () -> Unit,
    onSearchClick: () -> Unit,
    onMenuClick: (() -> Unit)?,
    scrollBehavior: TopAppBarScrollBehavior
) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        title = {
            // Beside a rail there is no button before it, so it starts where the covers do.
            val inset = if (onMenuClick == null) screenMargin() - APP_BAR_TITLE_INSET else 0.dp
            Column(Modifier.padding(start = inset)) {
                AppBarTitle(stringResource(R.string.library_title))
                if (progress != null) {
                    Text(
                        text = importSubtitle(progress),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onMenuClick != null) {
                TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = onMenuClick)
            }
        },
        actions = {
            TooltipIconButton(R.drawable.ic_search, stringResource(R.string.library_search), onClick = onSearchClick)
            TooltipIconButton(
                icon = if (hasFilters) R.drawable.ic_filter_alt_filled else R.drawable.ic_filter_alt,
                label = stringResource(
                    if (hasFilters) R.string.library_filter_sort_active else R.string.library_filter_sort
                ),
                onClick = onFilterClick
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    count: Int,
    isFavorite: Boolean,
    isAllSelected: Boolean,
    actions: LibraryActions,
    onRateClick: () -> Unit,
    onStatusClick: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior
) {
    // The number alone says little when read out.
    val description = pluralStringResource(R.plurals.library_selection_count, count, count)
    val favoriteLabel = stringResource(if (isFavorite) R.string.library_unfavorite else R.string.library_favorite)
    val removeLabel = stringResource(R.string.library_remove)
    val detailsLabel = stringResource(R.string.library_book_details)
    val statusLabel = stringResource(R.string.library_set_status)
    val rateLabel = stringResource(R.string.library_rate)
    val selectAllLabel =
        stringResource(if (isAllSelected) R.string.library_deselect_all else R.string.library_select_all)
    TopAppBar(
        scrollBehavior = scrollBehavior,
        title = { AppBarTitle(count.toString(), Modifier.semantics { contentDescription = description }) },
        navigationIcon = {
            TooltipIconButton(
                R.drawable.ic_close,
                stringResource(R.string.library_selection_clear),
                onClick = actions.onSelectionCleared
            )
        },
        actions = {
            // Favorite, and Details for one book, show as icons; the rest is in the menu, in this order, with Remove
            // last since it is the one to be careful with. The count includes the menu's own button.
            // Keyed on the item count: Material's menu reads a stale count and crashes if Details appears or goes
            // while it is open (Select all with one book chosen).
            key(count == 1) {
                AppBarRow(maxItemCount = if (count == 1) DETAILS_BAR_ITEMS else BAR_ITEMS) {
                    // Tapping a book reads it, so its details are asked for here.
                    if (count == 1) {
                        clickableItem(
                            onClick = actions.onSelectedDetailsClick,
                            icon = { Icon(painterResource(R.drawable.ic_info), contentDescription = detailsLabel) },
                            label = detailsLabel
                        )
                    }
                    clickableItem(
                        onClick = actions.onFavoriteSelectedToggled,
                        icon = {
                            Icon(
                                painter = painterResource(
                                    if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite
                                ),
                                contentDescription = favoriteLabel
                            )
                        },
                        label = favoriteLabel
                    )
                    clickableItem(
                        onClick = onStatusClick,
                        icon = { Icon(painterResource(R.drawable.ic_checklist), contentDescription = statusLabel) },
                        label = statusLabel
                    )
                    clickableItem(
                        onClick = onRateClick,
                        icon = { Icon(painterResource(R.drawable.ic_star), contentDescription = rateLabel) },
                        label = rateLabel
                    )
                    clickableItem(
                        onClick = { if (isAllSelected) actions.onSelectionCleared() else actions.onSelectAll() },
                        icon = { Icon(painterResource(R.drawable.ic_select_all), contentDescription = selectAllLabel) },
                        label = selectAllLabel
                    )
                    clickableItem(
                        onClick = actions.onRemoveSelected,
                        icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = removeLabel) },
                        label = removeLabel
                    )
                }
            }
        }
    )
}

// What the selected books count as. A field to pick from or type into, that applies on Apply.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusDialog(onApply: (StatusChoice) -> Unit, onDismiss: () -> Unit) {
    val labels = StatusChoice.entries.associateWith { stringResource(it.label()) }
    var text by rememberSaveable { mutableStateOf(labels.getValue(StatusChoice.AUTO)) }
    var isExpanded by remember { mutableStateOf(false) }
    val chosen = labels.entries.firstOrNull { it.value.equals(text.trim(), ignoreCase = true) }?.key
    // Typing narrows the list; a name already picked shows them all.
    val options = if (chosen != null) {
        labels.entries.toList()
    } else {
        labels.entries.filter { it.value.contains(text.trim(), ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_set_status)) },
        text = {
            ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = { isExpanded = it }) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        isExpanded = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                    label = { Text(stringResource(R.string.library_status_field)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) },
                    singleLine = true,
                    isError = chosen == null
                )
                ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
                    options.forEach { (_, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                text = label
                                isExpanded = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { chosen?.let(onApply) }, enabled = chosen != null) {
                Text(stringResource(R.string.library_status_apply))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@StringRes
private fun StatusChoice.label(): Int = when (this) {
    StatusChoice.AUTO -> R.string.library_status_auto
    StatusChoice.NOT_STARTED -> R.string.library_filter_not_started
    StatusChoice.READING -> R.string.library_filter_reading
    StatusChoice.FINISHED -> R.string.library_filter_finished
}

@Composable
private fun UndoResetSnackbar(states: List<ReadingSnapshot>, hostState: SnackbarHostState, actions: LibraryActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(states) {
        if (states.isEmpty()) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getQuantityString(R.plurals.library_reset_done, states.size, states.size),
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        when (result) {
            SnackbarResult.ActionPerformed -> currentActions.onUndoReset(states)
            SnackbarResult.Dismissed -> currentActions.onUndoResetExpired(states)
        }
    }
}

@Composable
private fun UndoRemovalSnackbar(removedIds: Set<Long>, hostState: SnackbarHostState, actions: LibraryActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(removedIds) {
        if (removedIds.isEmpty()) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getQuantityString(R.plurals.library_removed, removedIds.size, removedIds.size),
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        when (result) {
            SnackbarResult.ActionPerformed -> currentActions.onUndoRemove(removedIds)
            SnackbarResult.Dismissed -> currentActions.onUndoExpired(removedIds)
        }
    }
}

@Composable
private fun UpToDateToast(isUpToDate: Boolean, onShown: () -> Unit) {
    val context = LocalContext.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(isUpToDate) {
        if (!isUpToDate) return@LaunchedEffect
        context.toast(R.string.library_refresh_up_to_date)
        currentOnShown()
    }
}

@Composable
private fun ImportSummarySnackbar(summary: ImportSummary?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(summary) {
        if (summary == null) return@LaunchedEffect
        hostState.showSnackbar(summary.message(resources), duration = SnackbarDuration.Long)
        currentOnShown()
    }
}

private val PREVIEW_BOOKS = listOf("Middlemarch", "Dracula", "Persuasion", "Walden").mapIndexed { index, title ->
    Book(
        id = index.toLong(),
        uri = "content://books/$index",
        title = title,
        author = "An Author",
        description = null,
        publisher = null,
        language = null,
        coverPath = null,
        fileSize = 1,
        addedAt = 1,
        lastOpenedAt = null,
        progression = index / 4f,
        locator = null,
        isFinished = false,
        isMissing = index == 3,
        folderId = null
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 600)
@Composable
private fun LibraryScreenEmptyPreview() {
    SpineboundTheme(dynamicColor = false) {
        LibraryScreen(uiState = LibraryUiState(isLoading = false), actions = LibraryActions())
    }
}

@Preview(name = "Covers only")
@Preview(name = "Covers only dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LibraryScreenCoversPreview() {
    SpineboundTheme(dynamicColor = false) {
        LibraryScreen(
            uiState = LibraryUiState(isLoading = false, books = PREVIEW_BOOKS, layout = LibraryLayout.COVERS),
            actions = LibraryActions()
        )
    }
}

@Preview(name = "Covers without progress")
@Composable
private fun LibraryScreenCoversNoProgressPreview() {
    SpineboundTheme(dynamicColor = false) {
        LibraryScreen(
            uiState = LibraryUiState(
                isLoading = false,
                books = PREVIEW_BOOKS,
                layout = LibraryLayout.COVERS,
                progressStyle = ProgressStyle.NONE
            ),
            actions = LibraryActions()
        )
    }
}

@Preview(name = "Detailed list")
@Preview(name = "Detailed list dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LibraryScreenDetailsPreview() {
    SpineboundTheme(dynamicColor = false) {
        LibraryScreen(
            uiState = LibraryUiState(isLoading = false, books = PREVIEW_BOOKS, layout = LibraryLayout.DETAILS),
            actions = LibraryActions()
        )
    }
}

@Preview(name = "Books light")
@Preview(name = "Books dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Books wide", widthDp = 900, heightDp = 600)
@Composable
private fun LibraryScreenBooksPreview() {
    SpineboundTheme(dynamicColor = false) {
        LibraryScreen(
            uiState = LibraryUiState(isLoading = false, books = PREVIEW_BOOKS),
            actions = LibraryActions()
        )
    }
}
