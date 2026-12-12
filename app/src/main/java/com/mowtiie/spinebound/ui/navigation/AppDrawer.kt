package com.mowtiie.spinebound.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.LocalReservedWidth
import com.mowtiie.spinebound.ui.components.hasRoomForTwoPanes
import kotlin.reflect.KClass
import kotlinx.coroutines.launch

// The places the drawer leads to. Outlined icons, and the filled ones for the place being shown.
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int
) {
    LIBRARY(
        Library,
        Library::class,
        R.string.nav_library,
        R.drawable.ic_local_library,
        R.drawable.ic_local_library_filled
    ),
    BOOKMARKS(
        Bookmarks,
        Bookmarks::class,
        R.string.nav_bookmarks,
        R.drawable.ic_bookmarks,
        R.drawable.ic_bookmarks_filled
    ),
    HISTORY(History, History::class, R.string.nav_history, R.drawable.ic_history, R.drawable.ic_history_filled),
    SETTINGS(Settings, Settings::class, R.string.nav_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled)
}

// A modal drawer on narrower windows and a permanent one on expanded windows, shown only on the screens it leads
// to. The content is handed the way to open the drawer, or null when it is always open.
@Composable
fun AppDrawer(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    content: @Composable (onMenuClick: (() -> Unit)?) -> Unit
) {
    val entry by navController.currentBackStackEntryAsState()
    val current = TopLevelDestination.entries.firstOrNull { entry?.destination?.hasRoute(it.routeClass) == true }
    val isPermanent = hasRoomForTwoPanes()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // A drawer left open on a phone is not open when the window grows and it becomes permanent.
    LaunchedEffect(isPermanent) { if (isPermanent) drawerState.snapTo(DrawerValue.Closed) }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val menu = if (isPermanent) null else openDrawer
    val currentContent by rememberUpdatedState(content)
    val currentMenu by rememberUpdatedState(menu)
    // One composition of the screens, whichever drawer holds it, so a change of window width keeps their state.
    val body = remember { movableContentOf { currentContent(currentMenu) } }

    val sheetContent: @Composable () -> Unit = {
        DrawerItems(current) { destination ->
            // The drawer closes first, so the new screen is not composed while it is still sliding away.
            scope.launch {
                drawerState.close()
                if (destination != current) navController.navigateTo(destination)
            }
        }
    }
    if (isPermanent) {
        // The screens beside it have less room than the window, which they count on when choosing their panes.
        val reserved = if (current != null) DrawerDefaults.MaximumDrawerWidth else 0.dp
        PermanentNavigationDrawer(
            drawerContent = { if (current != null) PermanentDrawerSheet { sheetContent() } },
            modifier = modifier
        ) {
            CompositionLocalProvider(LocalReservedWidth provides reserved) { body() }
        }
    } else {
        ModalNavigationDrawer(
            drawerContent = { ModalDrawerSheet { sheetContent() } },
            modifier = modifier,
            drawerState = drawerState,
            gesturesEnabled = current != null,
            content = body
        )
    }
}

@Composable
private fun DrawerItems(current: TopLevelDestination?, onSelect: (TopLevelDestination) -> Unit) {
    AppBarTitle(
        text = stringResource(R.string.app_name),
        modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 16.dp),
        style = MaterialTheme.typography.titleLarge
    )
    TopLevelDestination.entries.forEach { destination ->
        val isSelected = destination == current
        NavigationDrawerItem(
            label = { Text(stringResource(destination.label)) },
            selected = isSelected,
            onClick = { onSelect(destination) },
            icon = {
                Icon(
                    painter = painterResource(if (isSelected) destination.selectedIcon else destination.icon),
                    contentDescription = null
                )
            },
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
        )
    }
}

// Each place keeps its own state, and Back from any of them returns to the library.
private fun NavHostController.navigateTo(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(Library) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
