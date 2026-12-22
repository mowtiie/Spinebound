package com.mowtiie.spinebound.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ToolbarItem
import com.mowtiie.spinebound.ui.components.ToolbarItemIcon
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.title

// The pinned buttons, then More with the rest.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReaderToolbar(uiState: ReaderUiState, actions: ReaderActions, pageTheme: PageTheme) {
    val available = ToolbarItem.entries.filter { it.isAvailable(uiState, actions) }
    val pinned = uiState.toolbarItems.filter { it in available }
    // Standard colors would vanish into the panel behind it.
    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
    ) {
        pinned.forEach { PinnedButton(it, uiState, actions, pageTheme) }
        MoreButton(available - pinned.toSet(), uiState, actions, pageTheme)
    }
}

// What this book, screen or device cannot do is left out, pinned or not.
private fun ToolbarItem.isAvailable(uiState: ReaderUiState, actions: ReaderActions): Boolean = when (this) {
    ToolbarItem.SEARCH -> uiState.isSearchable

    ToolbarItem.ROTATE -> actions.onRotateClick != null

    // Also offered with paginated pages, where it says what it needs.
    ToolbarItem.AUTO_SCROLL -> !uiState.isFixedLayout && !uiState.isScreenReaderOn

    else -> true
}

// What the button is called while reading, which can follow what it would do.
@Composable
private fun ToolbarItem.label(uiState: ReaderUiState, pageTheme: PageTheme): String = stringResource(
    when (this) {
        ToolbarItem.BOOKMARK ->
            if (uiState.pageBookmarks.isEmpty()) R.string.reader_bookmark_add else R.string.reader_bookmark_remove

        ToolbarItem.DAY_NIGHT ->
            if (pageTheme == PageTheme.NIGHT) R.string.reader_switch_to_day else R.string.reader_switch_to_night

        else -> title
    }
)

private fun ToolbarItem.perform(actions: ReaderActions) {
    when (this) {
        ToolbarItem.CONTENTS -> actions.onContentsClick()
        ToolbarItem.BOOKMARK -> actions.onBookmarkToggle()
        ToolbarItem.SEARCH -> actions.onSearchClick()
        ToolbarItem.DISPLAY_SETTINGS -> actions.onSettingsClick()
        ToolbarItem.DAY_NIGHT -> actions.onDayNightToggle()
        ToolbarItem.BOOK_DETAILS -> actions.onInfoClick()
        ToolbarItem.ROTATE -> actions.onRotateClick?.invoke()
        ToolbarItem.AUTO_SCROLL -> actions.onAutoScrollClick()
    }
}

// The bookmark is filled on a marked page, and by day the icon shows the night it would turn on.
private fun ToolbarItem.stateIcon(uiState: ReaderUiState, pageTheme: PageTheme): Int? = when {
    this == ToolbarItem.BOOKMARK && uiState.pageBookmarks.isNotEmpty() -> R.drawable.ic_bookmark_filled
    this == ToolbarItem.DAY_NIGHT && pageTheme == PageTheme.NIGHT -> R.drawable.ic_light_mode
    else -> null
}

@Composable
private fun PinnedButton(item: ToolbarItem, uiState: ReaderUiState, actions: ReaderActions, pageTheme: PageTheme) {
    val label = item.label(uiState, pageTheme)
    val stateIcon = item.stateIcon(uiState, pageTheme)
    when (item) {
        ToolbarItem.BOOKMARK -> Tooltip(label) {
            IconToggleButton(
                checked = uiState.pageBookmarks.isNotEmpty(),
                onCheckedChange = { item.perform(actions) },
                // The filled icon says it; the usual checked color would be lost on the toolbar.
                colors = IconButtonDefaults.iconToggleButtonColors(checkedContentColor = LocalContentColor.current)
            ) {
                Icon(painterResource(stateIcon ?: R.drawable.ic_bookmark), contentDescription = label)
            }
        }

        ToolbarItem.DAY_NIGHT -> TooltipIconButton(
            icon = stateIcon ?: R.drawable.ic_dark_mode,
            label = label,
            onClick = { item.perform(actions) }
        )

        else -> Tooltip(label) {
            IconButton(
                onClick = { item.perform(actions) },
                modifier = Modifier.semantics { contentDescription = label }
            ) {
                ToolbarItemIcon(item)
            }
        }
    }
}

@Composable
private fun MoreButton(items: List<ToolbarItem>, uiState: ReaderUiState, actions: ReaderActions, pageTheme: PageTheme) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(R.drawable.ic_more_vert, stringResource(R.string.reader_more), onClick = { isOpen = true })
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            items.forEach { item ->
                val stateIcon = item.stateIcon(uiState, pageTheme)
                DropdownMenuItem(
                    text = { Text(item.label(uiState, pageTheme)) },
                    leadingIcon = {
                        if (stateIcon != null) {
                            Icon(painterResource(stateIcon), contentDescription = null)
                        } else {
                            ToolbarItemIcon(item)
                        }
                    },
                    onClick = {
                        isOpen = false
                        item.perform(actions)
                    }
                )
            }
            if (items.isNotEmpty()) HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_customize_toolbar)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
                onClick = {
                    isOpen = false
                    actions.onCustomizeToolbarClick()
                }
            )
        }
    }
}
