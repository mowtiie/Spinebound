package com.mowtiie.spinebound.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mowtiie.spinebound.BuildConfig
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.security.rememberDeviceUnlock
import java.time.LocalDate

private const val EASTER_EGG_TAPS = 7
private const val BACKUP_TYPE = "application/json"

@Composable
fun SettingsRoute(
    onMenuClick: (() -> Unit)?,
    onWatchedFoldersClick: () -> Unit,
    onLicenseClick: () -> Unit,
    onReaderControlsClick: () -> Unit,
    onToolbarClick: () -> Unit,
    onShowLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    onCategorySelected: () -> Unit = {},
    page: (@Composable () -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val sourceUrl = stringResource(R.string.settings_source_url)
    val authorUrl = stringResource(R.string.settings_author_url)
    val supportUrl = stringResource(R.string.settings_support_url)
    val privacyUrl = stringResource(R.string.settings_privacy_url)
    val context = LocalContext.current
    val greeting = stringResource(R.string.settings_easter_egg)
    var versionTaps by remember { mutableIntStateOf(0) }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
        uri?.let { viewModel.onExportPicked(it.toString()) }
    }
    // Some file managers do not know the JSON type, so any file can be chosen and is checked when read.
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onImportPicked(it.toString()) }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.onBackupFolderPicked(it.toString()) }
    }
    val unlock = rememberDeviceUnlock(
        title = stringResource(R.string.lock_prompt_title),
        onSuccess = viewModel::onAppLockConfirmed
    )
    val backupName = stringResource(R.string.settings_backup_file_name, LocalDate.now().toString())

    SettingsScreen(
        uiState = uiState,
        actions = SettingsActions(
            onMenuClick = onMenuClick,
            onThemeModeSelected = viewModel::onThemeModeSelected,
            onDynamicColorChanged = viewModel::onDynamicColorChanged,
            onContrastSelected = viewModel::onContrastSelected,
            onReaderThemeSelected = viewModel::onReaderThemeSelected,
            onFontSelected = viewModel::onFontSelected,
            onReadingModeSelected = viewModel::onReadingModeSelected,
            onReaderControlsClick = onReaderControlsClick,
            onToolbarClick = onToolbarClick,
            onKeepScreenOnChanged = viewModel::onKeepScreenOnChanged,
            onContinueReadingCarouselChanged = viewModel::onContinueReadingCarouselChanged,
            onWatchedFoldersClick = onWatchedFoldersClick,
            onRescanClick = viewModel::onRescanClick,
            onScanResultShown = viewModel::onScanResultShown,
            onMissingBooksSelected = viewModel::onMissingBooksSelected,
            onAppLockClick = { if (viewModel.onAppLockRequested()) unlock() },
            onAppLockDelaySelected = viewModel::onAppLockDelaySelected,
            onBlockScreenshotsChanged = viewModel::onBlockScreenshotsChanged,
            onSecuritySettingsClick = {
                viewModel.onScreenLockMissingDismissed()
                runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
            },
            onScreenLockMissingDismissed = viewModel::onScreenLockMissingDismissed,
            onExportClick = { exportPicker.launch(backupName) },
            onImportClick = { importPicker.launch(arrayOf(BACKUP_TYPE, "*/*")) },
            onImportConfirmed = viewModel::onImportConfirmed,
            onImportDismissed = viewModel::onImportDismissed,
            onEmptyLibraryConfirmed = viewModel::onEmptyLibraryConfirmed,
            onLibraryEmptiedShown = viewModel::onLibraryEmptiedShown,
            // To the library, or clearing what hides the books would show nothing for it.
            onShowAllBooksClick = {
                viewModel.onShowAllBooksClick()
                onShowLibrary()
            },
            onBackupOutcomeShown = viewModel::onBackupOutcomeShown,
            onAutoBackupChanged = { enabled ->
                if (enabled && !uiState.autoBackup.isFolderUsable) {
                    folderPicker.launch(null)
                } else {
                    viewModel.onAutoBackupChanged(enabled)
                }
            },
            onBackupFolderClick = { folderPicker.launch(null) },
            onBackupFrequencySelected = viewModel::onBackupFrequencySelected,
            onBackupsKeptSelected = viewModel::onBackupsKeptSelected,
            onBackUpNowClick = viewModel::onBackUpNowClick,
            onBackupRunResultShown = viewModel::onBackupRunResultShown,
            onVersionClick = {
                versionTaps++
                if (versionTaps == EASTER_EGG_TAPS) {
                    versionTaps = 0
                    Toast.makeText(context, greeting, Toast.LENGTH_SHORT).show()
                }
            },
            // No app able to open a link is not worth a crash.
            onAuthorClick = { runCatching { uriHandler.openUri(authorUrl) } },
            onSourceClick = { runCatching { uriHandler.openUri(sourceUrl) } },
            onSupportClick = { runCatching { uriHandler.openUri(supportUrl) } },
            onPrivacyClick = { runCatching { uriHandler.openUri(privacyUrl) } },
            onLicenseClick = onLicenseClick
        ),
        version = BuildConfig.VERSION_NAME,
        isDynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        modifier = modifier,
        onCategorySelected = onCategorySelected,
        page = page
    )
}
