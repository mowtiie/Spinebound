package com.mowtiie.spinebound.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.mowtiie.spinebound.ui.components.FixedPane
import com.mowtiie.spinebound.ui.components.LocalAnimatedVisibilityScope
import com.mowtiie.spinebound.ui.components.TwoPanes
import com.mowtiie.spinebound.ui.components.hasRoomForTwoPanes
import com.mowtiie.spinebound.ui.details.BookDetailsRoute
import com.mowtiie.spinebound.ui.edit.EditBookRoute
import com.mowtiie.spinebound.ui.library.LibraryRoute

private const val NO_BOOK = -1L

// On expanded windows a picked book's details open beside the library; on others they are their own screen.
@Composable
fun LibraryPanes(
    onOpenDetails: (Long) -> Unit,
    onRead: (Long) -> Unit,
    onBookmarks: (Long) -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val isWide = hasRoomForTwoPanes()
    var selected by rememberSaveable { mutableStateOf(NO_BOOK) }
    val currentOnOpenDetails by rememberUpdatedState(onOpenDetails)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // A window made narrower with a book open shows it as its own screen instead.
    LaunchedEffect(isWide, selected) {
        if (isWide || selected == NO_BOOK) return@LaunchedEffect
        lifecycle.withResumed {
            currentOnOpenDetails(selected)
            selected = NO_BOOK
        }
    }

    val hasDetail = isWide && selected != NO_BOOK
    // The editor takes the place of the details, and goes back to them. A different book starts without it.
    var isEditing by rememberSaveable(selected) { mutableStateOf(false) }
    var isEditSaved by rememberSaveable { mutableStateOf(false) }
    // Covers appear in both panes at once, so on a wide window neither can carry one to another screen.
    val coverScope = if (isWide) null else LocalAnimatedVisibilityScope.current
    // The library is composed in this one place at every width. A second one would lose its scroll position,
    // its search and the answer from an open file picker when the window changes size.
    TwoPanes(
        hasDetail = hasDetail,
        // The grid is the main thing, so it takes what the details leave.
        fixed = FixedPane.DETAIL,
        list = {
            // Before the library, so that its search and selection answer Back first.
            BackHandler(enabled = hasDetail && !isEditing) { selected = NO_BOOK }
            CompositionLocalProvider(LocalAnimatedVisibilityScope provides coverScope) {
                LibraryRoute(
                    onReadClick = onRead,
                    onDetailsClick = { if (isWide) selected = it else onOpenDetails(it) },
                    onMenuClick = onMenuClick,
                    opensBeside = isWide,
                    openBookId = selected.takeIf { hasDetail }
                )
            }
        },
        detail = {
            if (hasDetail) {
                // A new screen for each book, so scrolling and messages do not carry over.
                key(selected) {
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides null) {
                        if (isEditing) {
                            EditBookRoute(
                                bookId = selected,
                                onClose = { isEditing = false },
                                onSaved = {
                                    isEditing = false
                                    isEditSaved = true
                                }
                            )
                        } else {
                            BookDetailsRoute(
                                bookId = selected,
                                onBackClick = { selected = NO_BOOK },
                                onReadClick = onRead,
                                onBookmarksClick = onBookmarks,
                                onEditClick = { isEditing = true },
                                isEditSaved = isEditSaved,
                                onEditSavedShown = { isEditSaved = false },
                                isInPane = true
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier
    )
}
