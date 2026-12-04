package com.mowtiie.spinebound.ui.settings

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mowtiie.spinebound.BuildConfig
import com.mowtiie.spinebound.R

@Composable
fun SettingsRoute(
    onBackClick: () -> Unit,
    onWatchedFoldersClick: () -> Unit,
    onLicenseClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val sourceUrl = stringResource(R.string.settings_source_url)

    SettingsScreen(
        uiState = uiState,
        actions = SettingsActions(
            onBackClick = onBackClick,
            onThemeModeSelected = viewModel::onThemeModeSelected,
            onDynamicColorChanged = viewModel::onDynamicColorChanged,
            onContrastSelected = viewModel::onContrastSelected,
            onReaderThemeSelected = viewModel::onReaderThemeSelected,
            onFontSelected = viewModel::onFontSelected,
            onReadingModeSelected = viewModel::onReadingModeSelected,
            onTapZonesChanged = viewModel::onTapZonesChanged,
            onVolumeKeysChanged = viewModel::onVolumeKeysChanged,
            onKeepScreenOnChanged = viewModel::onKeepScreenOnChanged,
            onWatchedFoldersClick = onWatchedFoldersClick,
            onRescanClick = viewModel::onRescanClick,
            onScanResultShown = viewModel::onScanResultShown,
            onMissingBooksSelected = viewModel::onMissingBooksSelected,
            // No app able to open the link is not worth a crash.
            onSourceClick = { runCatching { uriHandler.openUri(sourceUrl) } },
            onLicenseClick = onLicenseClick
        ),
        version = BuildConfig.VERSION_NAME,
        isDynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        modifier = modifier
    )
}
