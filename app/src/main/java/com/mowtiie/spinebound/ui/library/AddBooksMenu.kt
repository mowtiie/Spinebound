package com.mowtiie.spinebound.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R

@Composable
internal fun AddBooksMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAddFilesClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    modifier: Modifier = Modifier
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
                containerColor = { progress -> lerp(closedColor, openColor, progress) }
            ) {
                Icon(
                    imageVector = if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add,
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
            icon = { Icon(painterResource(R.drawable.ic_file), contentDescription = null) }
        )
        FloatingActionButtonMenuItem(
            onClick = {
                onExpandedChange(false)
                onAddFolderClick()
            },
            text = { Text(stringResource(R.string.library_add_folder)) },
            icon = { Icon(painterResource(R.drawable.ic_folder), contentDescription = null) }
        )
    }
}
