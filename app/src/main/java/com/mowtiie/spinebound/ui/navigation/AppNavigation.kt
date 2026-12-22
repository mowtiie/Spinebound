package com.mowtiie.spinebound.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.NavigationKind
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.navigationKind
import com.mowtiie.spinebound.ui.components.windowSize
import kotlin.reflect.KClass
import kotlinx.coroutines.launch

private const val SLIM_RAIL_MAX_FONT_SCALE = 1.3f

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
    NOTEBOOK(
        Notebook,
        Notebook::class,
        R.string.nav_notebook,
        R.drawable.ic_edit_note,
        R.drawable.ic_edit_note_filled
    ),
    HISTORY(History, History::class, R.string.nav_history, R.drawable.ic_history, R.drawable.ic_history_filled),
    SETTINGS(Settings, Settings::class, R.string.nav_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled)
}

// A modal drawer on narrow or short windows and a rail on wider ones, shown only on the screens it leads to. The
// content is handed the way to open the drawer, or null when there is none to open.
@Composable
fun AppNavigation(
    navController: NavHostController,
    isRailExpanded: Boolean,
    onRailExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (onMenuClick: (() -> Unit)?) -> Unit
) {
    val entry by navController.currentBackStackEntryAsState()
    val current = TopLevelDestination.entries.firstOrNull { entry?.destination?.hasRoute(it.routeClass) == true }
    val kind = navigationKind(windowSize())
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // A drawer left open on a phone is not open when the window grows and it becomes a rail.
    LaunchedEffect(kind) { if (kind != NavigationKind.MODAL_DRAWER) drawerState.snapTo(DrawerValue.Closed) }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val menu = openDrawer.takeIf { kind == NavigationKind.MODAL_DRAWER }
    val currentContent by rememberUpdatedState(content)
    val currentMenu by rememberUpdatedState(menu)
    // One composition of the screens, whatever is beside them, so a change of window width keeps their state.
    val body = remember { movableContentOf { currentContent(currentMenu) } }

    val select: (TopLevelDestination) -> Unit = { destination ->
        if (destination != current) navController.navigateTo(destination)
    }
    // Registered here, where they stay whatever becomes of the rail while a picker is open. What is picked is
    // shown arriving in the library.
    val addBooks: AddBooksViewModel = hiltViewModel()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        addBooks.onFilesPicked(uris.map { it.toString() })
        navController.navigateTo(TopLevelDestination.LIBRARY)
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        addBooks.onFolderPicked(uri.toString())
        navController.navigateTo(TopLevelDestination.LIBRARY)
    }
    val adding = AddActions(
        onFiles = { filePicker.launch(arrayOf("application/epub+zip")) },
        onFolder = { folderPicker.launch(null) }
    )
    if (kind == NavigationKind.MODAL_DRAWER) {
        ModalNavigationDrawer(
            drawerContent = {
                ModalDrawerSheet {
                    DrawerItems(current) { destination ->
                        // The drawer closes first, so the new screen is not composed while it is still sliding away.
                        scope.launch {
                            drawerState.close()
                            select(destination)
                        }
                    }
                }
            },
            modifier = modifier,
            drawerState = drawerState,
            gesturesEnabled = current != null,
            content = body
        )
    } else {
        Row(modifier.fillMaxSize()) {
            if (current != null) {
                if (kind == NavigationKind.WIDE_RAIL) {
                    ExpandingRail(current, isRailExpanded, onRailExpandedChange, adding, select)
                } else {
                    OverlayRail(current, adding, select)
                }
            }
            // The rail already stands clear of what the system draws at the start edge.
            val consumed = if (current != null) {
                WideNavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start)
            } else {
                WindowInsets()
            }
            Box(Modifier.weight(1f).consumeWindowInsets(consumed)) { body() }
        }
    }
}

private class AddActions(val onFiles: () -> Unit, val onFolder: () -> Unit)

// Opens and closes beside the screens.
@Composable
private fun ExpandingRail(
    current: TopLevelDestination,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    adding: AddActions,
    onSelect: (TopLevelDestination) -> Unit
) {
    val value = if (isExpanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed
    val state = rememberWideNavigationRailState(value)
    LaunchedEffect(value) { if (isExpanded) state.expand() else state.collapse() }
    WideNavigationRail(
        state = state,
        header = { RailHeader(isExpanded, adding) { onExpandedChange(!isExpanded) } },
        arrangement = Arrangement.Center
    ) { RailItems(current, isExpanded, onSelect) }
}

// Opens over the screens, and closes once a place is picked.
@Composable
private fun OverlayRail(current: TopLevelDestination, adding: AddActions, onSelect: (TopLevelDestination) -> Unit) {
    val state = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val isExpanded = state.targetValue == WideNavigationRailValue.Expanded
    ModalWideNavigationRail(
        state = state,
        header = { RailHeader(isExpanded, adding) { scope.launch { state.toggle() } } },
        arrangement = Arrangement.Center
    ) {
        RailItems(current, isExpanded) { destination ->
            scope.launch {
                state.collapse()
                onSelect(destination)
            }
        }
    }
}

// The menu button, and under it the button that adds books.
@Composable
private fun RailHeader(isExpanded: Boolean, adding: AddActions, onMenuClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MenuButton(isExpanded, onMenuClick)
        AddButton(isExpanded, adding)
    }
}

// The phone's button menu only opens upwards, so from the top of a rail it is a dropdown.
@Composable
private fun AddButton(isExpanded: Boolean, adding: AddActions) {
    var isOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.library_add_menu)
    val icon = painterResource(R.drawable.ic_add)
    Box(Modifier.padding(start = 20.dp)) {
        if (isExpanded) {
            ExtendedFloatingActionButton(
                text = { Text(label) },
                icon = { Icon(icon, contentDescription = null) },
                onClick = { isOpen = true },
                elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation()
            )
        } else {
            FloatingActionButton(
                onClick = { isOpen = true },
                elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation()
            ) { Icon(icon, contentDescription = label) }
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_add_files)) },
                onClick = {
                    isOpen = false
                    adding.onFiles()
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_draft_filled), contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_add_folder)) },
                onClick = {
                    isOpen = false
                    adding.onFolder()
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_folder_filled), contentDescription = null) }
            )
        }
    }
}

@Composable
private fun MenuButton(isExpanded: Boolean, onClick: () -> Unit) {
    TooltipIconButton(
        icon = if (isExpanded) R.drawable.ic_menu_open else R.drawable.ic_menu,
        label = stringResource(if (isExpanded) R.string.nav_collapse else R.string.nav_expand),
        onClick = onClick,
        // In line with the icons under it.
        modifier = Modifier.padding(start = 24.dp)
    )
}

@Composable
private fun RailItems(current: TopLevelDestination, isExpanded: Boolean, onSelect: (TopLevelDestination) -> Unit) {
    TopLevelDestination.entries.forEach { destination ->
        val isSelected = destination == current
        WideNavigationRailItem(
            selected = isSelected,
            onClick = { onSelect(destination) },
            icon = { DestinationIcon(destination, isSelected) },
            label = { RailLabel(stringResource(destination.label), isExpanded) },
            railExpanded = isExpanded
        )
    }
}

@Composable
private fun DestinationIcon(destination: TopLevelDestination, isSelected: Boolean) {
    Icon(
        painter = painterResource(if (isSelected) destination.selectedIcon else destination.icon),
        contentDescription = null
    )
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
            icon = { DestinationIcon(destination, isSelected) },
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

// Under an icon on the slim rail there is no width for very large text, which would break words apart.
@Composable
private fun RailLabel(text: String, isExpanded: Boolean) {
    val density = LocalDensity.current
    val fontScale = if (isExpanded) density.fontScale else density.fontScale.coerceAtMost(SLIM_RAIL_MAX_FONT_SCALE)
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) { Text(text) }
}
