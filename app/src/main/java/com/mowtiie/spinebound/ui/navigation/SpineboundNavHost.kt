package com.mowtiie.spinebound.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.PlaceholderScreen
import com.mowtiie.spinebound.ui.library.LibraryRoute

@Composable
fun SpineboundNavHost(modifier: Modifier = Modifier, navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Library, modifier = modifier) {
        composable<Library> {
            LibraryRoute(onSettingsClick = dropUnlessResumed { navController.navigate(Settings) })
        }
        placeholder<BookDetails>(R.string.book_details_title, navController)
        placeholder<Reader>(R.string.reader_title, navController)
        placeholder<Settings>(R.string.settings_title, navController)
        placeholder<WatchedFolders>(R.string.watched_folders_title, navController)
    }
}

private inline fun <reified T : Any> NavGraphBuilder.placeholder(
    @StringRes title: Int,
    navController: NavHostController
) {
    composable<T> {
        PlaceholderScreen(title = title, onBackClick = dropUnlessResumed { navController.popBackStack() })
    }
}
