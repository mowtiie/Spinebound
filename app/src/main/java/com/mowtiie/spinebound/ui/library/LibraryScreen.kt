package com.mowtiie.spinebound.ui.library

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.EmptyState
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onAddBooksClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val horizontalMargin = if (isAtLeastMedium) 24.dp else 16.dp

    Scaffold(
        modifier = modifier,
        topBar = {
            // Becomes a search app bar when search lands in milestone 2.
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                navigationIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_logo),
                        contentDescription = null,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.library_open_settings)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // The book grid and list arrive with importing in milestone 2.
            if (uiState.isEmpty) {
                EmptyState(
                    illustration = R.drawable.ic_empty_shelf,
                    title = R.string.library_empty_title,
                    actionLabel = R.string.library_empty_add_books,
                    onActionClick = onAddBooksClick,
                    horizontalMargin = horizontalMargin
                )
            }
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 600)
@Composable
private fun LibraryScreenEmptyPreview() {
    SpineboundTheme(dynamicColor = false) {
        LibraryScreen(
            uiState = LibraryUiState(isLoading = false),
            onAddBooksClick = {},
            onSettingsClick = {}
        )
    }
}
