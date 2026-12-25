package com.mowtiie.spinebound.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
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
import com.mowtiie.spinebound.ui.components.hasRoomForTwoPanes
import com.mowtiie.spinebound.ui.controls.ReaderControlsRoute
import com.mowtiie.spinebound.ui.folders.WatchedFoldersRoute
import com.mowtiie.spinebound.ui.settings.LicenseRoute
import com.mowtiie.spinebound.ui.settings.SettingsRoute
import com.mowtiie.spinebound.ui.toolbar.ToolbarRoute

// The screens that are reached from Settings.
private enum class SettingsPage(val route: Any) {
    WATCHED_FOLDERS(WatchedFolders),
    READER_CONTROLS(ReaderControls),
    TOOLBAR(ReaderToolbarSettings),
    LICENSE(License)
}

// Beside the categories where there are two panes; a screen of its own otherwise.
@Composable
fun SettingsPanes(
    onOpenScreen: (Any) -> Unit,
    onShowLibrary: () -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val isWide = hasRoomForTwoPanes()
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val currentOnOpenScreen by rememberUpdatedState(onOpenScreen)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // A window made narrower with one open shows it as its own screen instead.
    LaunchedEffect(isWide, page) {
        val open = page
        if (isWide || open == null) return@LaunchedEffect
        lifecycle.withResumed {
            currentOnOpenScreen(open.route)
            page = null
        }
    }
    val show: (SettingsPage) -> Unit = { if (isWide) page = it else onOpenScreen(it.route) }
    val close = { page = null }
    BackHandler(enabled = isWide && page != null, onBack = close)

    val shown = page.takeIf { isWide }
    SettingsRoute(
        onMenuClick = onMenuClick,
        onWatchedFoldersClick = { show(SettingsPage.WATCHED_FOLDERS) },
        onLicenseClick = { show(SettingsPage.LICENSE) },
        onReaderControlsClick = { show(SettingsPage.READER_CONTROLS) },
        onToolbarClick = { show(SettingsPage.TOOLBAR) },
        onShowLibrary = onShowLibrary,
        modifier = modifier,
        onCategorySelected = close,
        page = shown?.let {
            {
                key(it) {
                    when (it) {
                        SettingsPage.WATCHED_FOLDERS -> WatchedFoldersRoute(onBackClick = close)
                        SettingsPage.READER_CONTROLS -> ReaderControlsRoute(onBackClick = close)
                        SettingsPage.TOOLBAR -> ToolbarRoute(onBackClick = close)
                        SettingsPage.LICENSE -> LicenseRoute(onBackClick = close)
                    }
                }
            }
        }
    )
}
