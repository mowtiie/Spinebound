package com.mowtiie.spinebound.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.mowtiie.spinebound.ui.components.LocalAnimatedVisibilityScope
import com.mowtiie.spinebound.ui.components.LocalSharedTransitionScope
import com.mowtiie.spinebound.ui.controls.ReaderControlsRoute
import com.mowtiie.spinebound.ui.details.BookDetailsRoute
import com.mowtiie.spinebound.ui.edit.EditBookRoute
import com.mowtiie.spinebound.ui.folders.WatchedFoldersRoute
import com.mowtiie.spinebound.ui.history.HistoryRoute
import com.mowtiie.spinebound.ui.notebook.NotebookRoute
import com.mowtiie.spinebound.ui.reader.ReaderRoute
import com.mowtiie.spinebound.ui.settings.LicenseRoute
import com.mowtiie.spinebound.ui.settings.SettingsRoute
import com.mowtiie.spinebound.ui.toolbar.ToolbarRoute

// Set on the details screen's entry when the editor above it saves, so that the screen says so once.
private const val KEY_EDIT_SAVED = "edit_saved"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SpineboundNavHost(
    isRailExpanded: Boolean,
    onRailExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    SharedTransitionLayout(modifier = modifier) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            AppNavigation(navController, isRailExpanded, onRailExpandedChange) { onMenuClick ->
                NavHost(
                    navController = navController,
                    startDestination = Library,
                    enterTransition = { enterTransition() },
                    exitTransition = { exitTransition() },
                    popEnterTransition = { enterTransition() },
                    popExitTransition = { exitTransition() }
                ) {
                    composable<Library> { entry ->
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            LibraryPanes(
                                onOpenDetails = { navController.navigateFrom(entry, BookDetails(it)) },
                                onRead = { navController.navigateFrom(entry, Reader(it)) },
                                onBookmarks = { navController.navigateFrom(entry, Reader(it, openBookmarks = true)) },
                                onMenuClick = onMenuClick
                            )
                        }
                    }
                    composable<BookDetails> { entry ->
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            val details = entry.toRoute<BookDetails>()
                            val isEditSaved by entry.savedStateHandle.getStateFlow(KEY_EDIT_SAVED, false)
                                .collectAsStateWithLifecycle()
                            BookDetailsRoute(
                                bookId = details.bookId,
                                isOpenedFromReader = details.fromReader,
                                onBackClick = dropUnlessResumed { navController.popBackStack() },
                                onReadClick = {
                                    // The book is already open underneath, so reading means going back to it.
                                    if (details.fromReader) {
                                        navController.popFrom(entry)
                                    } else {
                                        navController.navigateFrom(entry, Reader(it))
                                    }
                                },
                                onBookmarksClick = {
                                    navController.navigateFrom(entry, Reader(it, openBookmarks = true))
                                },
                                onEditClick = { navController.navigateFrom(entry, EditBook(it)) },
                                isEditSaved = isEditSaved,
                                onEditSavedShown = { entry.savedStateHandle[KEY_EDIT_SAVED] = false },
                                onRemoved = {
                                    // The reader underneath has nothing left to show either.
                                    if (details.fromReader) {
                                        navController.popBackStack<Reader>(inclusive = true)
                                    } else {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }
                    }
                    composable<EditBook> {
                        CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                            EditBookRoute(
                                bookId = it.toRoute<EditBook>().bookId,
                                onClose = dropUnlessResumed { navController.popBackStack() },
                                onSaved = {
                                    navController.previousBackStackEntry?.savedStateHandle?.set(KEY_EDIT_SAVED, true)
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                    composable<Reader> { entry ->
                        val bookId = entry.toRoute<Reader>().bookId
                        ReaderRoute(
                            onBackClick = dropUnlessResumed { navController.popBackStack() },
                            onInfoClick = { navController.navigateFrom(entry, BookDetails(bookId, fromReader = true)) },
                            onReaderControlsClick = { navController.navigateFrom(entry, ReaderControls) },
                            onCustomizeToolbarClick = { navController.navigateFrom(entry, ReaderToolbarSettings) }
                        )
                    }
                    composable<Notebook> { entry ->
                        NotebookRoute(
                            onBookmarkClick = { bookId, bookmarkId ->
                                navController.navigateFrom(entry, Reader(bookId, bookmarkId = bookmarkId))
                            },
                            onHighlightClick = { bookId, highlightId ->
                                navController.navigateFrom(entry, Reader(bookId, highlightId = highlightId))
                            },
                            onMissingBookClick = { navController.navigateFrom(entry, BookDetails(it)) },
                            onMenuClick = onMenuClick
                        )
                    }
                    composable<History> { entry ->
                        HistoryRoute(
                            onReadClick = { navController.navigateFrom(entry, Reader(it)) },
                            onDetailsClick = { navController.navigateFrom(entry, BookDetails(it)) },
                            onMenuClick = onMenuClick
                        )
                    }
                    composable<Settings> { entry ->
                        SettingsRoute(
                            onMenuClick = onMenuClick,
                            onWatchedFoldersClick = { navController.navigateFrom(entry, WatchedFolders) },
                            onLicenseClick = { navController.navigateFrom(entry, License) },
                            onReaderControlsClick = { navController.navigateFrom(entry, ReaderControls) },
                            onToolbarClick = { navController.navigateFrom(entry, ReaderToolbarSettings) }
                        )
                    }
                    composable<ReaderControls> { entry ->
                        ReaderControlsRoute(
                            onBackClick = dropUnlessResumed { navController.popBackStack() }
                        )
                    }
                    composable<ReaderToolbarSettings> {
                        ToolbarRoute(onBackClick = dropUnlessResumed { navController.popBackStack() })
                    }
                    composable<License> {
                        LicenseRoute(onBackClick = dropUnlessResumed { navController.popBackStack() })
                    }
                    composable<WatchedFolders> {
                        WatchedFoldersRoute(onBackClick = dropUnlessResumed { navController.popBackStack() })
                    }
                }
            }
        }
    }
}

private fun NavHostController.popFrom(entry: NavBackStackEntry) {
    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) popBackStack()
}

// A second tap during a transition must not open a screen twice.
private fun NavHostController.navigateFrom(entry: NavBackStackEntry, route: Any) {
    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) navigate(route)
}
