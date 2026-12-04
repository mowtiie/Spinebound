package com.mowtiie.spinebound.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.LocalAnimatedVisibilityScope
import com.mowtiie.spinebound.ui.components.LocalSharedTransitionScope
import com.mowtiie.spinebound.ui.components.PlaceholderScreen
import com.mowtiie.spinebound.ui.details.BookDetailsRoute
import com.mowtiie.spinebound.ui.library.LibraryRoute
import com.mowtiie.spinebound.ui.reader.ReaderRoute

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SpineboundNavHost(modifier: Modifier = Modifier, navController: NavHostController = rememberNavController()) {
    SharedTransitionLayout(modifier = modifier) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(navController = navController, startDestination = Library) {
                composable<Library> { entry ->
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        LibraryRoute(
                            onBookClick = { navController.navigateFrom(entry, BookDetails(it)) },
                            onContinueReadingClick = { navController.navigateFrom(entry, Reader(it)) },
                            onSettingsClick = dropUnlessResumed { navController.navigate(Settings) }
                        )
                    }
                }
                composable<BookDetails> { entry ->
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        BookDetailsRoute(
                            onBackClick = dropUnlessResumed { navController.popBackStack() },
                            onReadClick = { navController.navigateFrom(entry, Reader(it)) },
                            onBookmarksClick = {
                                navController.navigateFrom(entry, Reader(it, openBookmarks = true))
                            }
                        )
                    }
                }
                composable<Reader> {
                    ReaderRoute(onBackClick = dropUnlessResumed { navController.popBackStack() })
                }
                placeholder<Settings>(R.string.settings_title, navController)
                placeholder<WatchedFolders>(R.string.watched_folders_title, navController)
            }
        }
    }
}

// A second tap during a transition must not open a screen twice.
private fun NavHostController.navigateFrom(entry: NavBackStackEntry, route: Any) {
    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) navigate(route)
}

private inline fun <reified T : Any> NavGraphBuilder.placeholder(
    @StringRes title: Int,
    navController: NavHostController
) {
    composable<T> {
        PlaceholderScreen(title = title, onBackClick = dropUnlessResumed { navController.popBackStack() })
    }
}
