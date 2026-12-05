package com.mowtiie.spinebound.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddBooksMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAddFilesClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    modifier: Modifier = Modifier,
    isButtonVisible: Boolean = true
) {
    BackHandler(enabled = expanded) { onExpandedChange(false) }
    val closedColor = MaterialTheme.colorScheme.primaryContainer
    val openColor = MaterialTheme.colorScheme.primary
    val closedContent = MaterialTheme.colorScheme.onPrimaryContainer
    val openContent = MaterialTheme.colorScheme.onPrimary

    FloatingActionButtonMenu(
        expanded = expanded,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = onExpandedChange,
                modifier = Modifier.animateFloatingActionButton(isButtonVisible, Alignment.BottomEnd),
                containerColor = { progress -> lerp(closedColor, openColor, progress) }
            ) {
                Icon(
                    painter = painterResource(
                        if (checkedProgress > 0.5f) R.drawable.ic_close else R.drawable.ic_add
                    ),
                    contentDescription = stringResource(
                        if (expanded) R.string.library_add_menu_close else R.string.library_add_menu
                    ),
                    tint = lerp(closedContent, openContent, checkedProgress)
                )
            }
        }
    ) {
        FloatingActionButtonMenuItem(
            onClick = {
                onExpandedChange(false)
                onAddFilesClick()
            },
            text = { Text(stringResource(R.string.library_add_files)) },
            icon = { Icon(painterResource(R.drawable.ic_draft_filled), contentDescription = null) }
        )
        FloatingActionButtonMenuItem(
            onClick = {
                onExpandedChange(false)
                onAddFolderClick()
            },
            text = { Text(stringResource(R.string.library_add_folder)) },
            icon = { Icon(painterResource(R.drawable.ic_folder_filled), contentDescription = null) }
        )
    }
}
