@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.settings

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.AutoBackupState
import com.mowtiie.spinebound.domain.model.BACKUPS_KEPT_OPTIONS
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BackupRunResult
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.ChoiceDialog
import com.mowtiie.spinebound.ui.components.FixedPane
import com.mowtiie.spinebound.ui.components.SettingRow
import com.mowtiie.spinebound.ui.components.SettingsGroup
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.TwoPanes
import com.mowtiie.spinebound.ui.components.hasRoomForTwoPanes
import com.mowtiie.spinebound.ui.components.message
import com.mowtiie.spinebound.ui.components.screenMargin
import com.mowtiie.spinebound.ui.components.toast
import com.mowtiie.spinebound.ui.security.LocalAppLocked
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

// Rows wider than this leave a switch far from its label.
private val ROWS_MAX_WIDTH = 640.dp

private val FAILED_RESULTS = setOf(BackupRunResult.FOLDER_UNAVAILABLE, BackupRunResult.FAILED)

// Which single-choice dialog is open.
private enum class Choice {
    NONE,
    THEME,
    CONTRAST,
    PAGE_THEME,
    FONT,
    LAYOUT,
    MISSING_BOOKS,
    BACKUP_FREQUENCY,
    BACKUPS_KEPT,
    LOCK_DELAY,
    EMPTY_LIBRARY
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    actions: SettingsActions,
    version: String,
    isDynamicColorAvailable: Boolean,
    modifier: Modifier = Modifier,
    onCategorySelected: () -> Unit = {},
    // A screen reached from a row, shown in place of the category's rows where there are two panes.
    page: (@Composable () -> Unit)? = null
) {
    val isWide = hasRoomForTwoPanes()
    val margin = screenMargin()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    var choice by rememberSaveable { mutableStateOf(Choice.NONE) }
    ScanResultToast(uiState, actions.onScanResultShown)
    BackupSnackbar(uiState, snackbarHostState, actions.onShowAllBooksClick, actions.onBackupOutcomeShown)
    BackupRunNotice(uiState.backupRunResult, snackbarHostState, actions.onBackupRunResultShown)
    EmptiedToast(uiState.isLibraryEmptied, actions.onLibraryEmptiedShown)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { AppBarTitle(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    actions.onMenuClick?.let {
                        TooltipIconButton(R.drawable.ic_menu, stringResource(R.string.nav_open), onClick = it)
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        // Stored values are not shown until they are read, so no switch is seen to flip.
        if (uiState.isLoading) return@Scaffold
        val content: @Composable (SettingsCategory) -> Unit = { category ->
            CategorySettings(category, uiState, actions, version, isDynamicColorAvailable) { choice = it }
        }
        if (isWide) {
            var selected by rememberSaveable { mutableStateOf(SettingsCategory.APPEARANCE) }
            TwoPanes(
                hasDetail = true,
                fixed = FixedPane.LIST,
                list = {
                    CategoryList(
                        selected,
                        summaries = categorySummaries(uiState, version),
                        onSelected = {
                            selected = it
                            onCategorySelected()
                        }
                    )
                },
                detail = {
                    if (page != null) {
                        page()
                    } else {
                        // Each category starts at its own top.
                        key(selected) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(end = 24.dp, bottom = 24.dp)
                            ) {
                                Column(Modifier.widthIn(max = ROWS_MAX_WIDTH).fillMaxWidth()) {
                                    if (selected == SettingsCategory.READING) {
                                        SamplePage(uiState.reader, Modifier.padding(top = 16.dp))
                                    }
                                    content(selected)
                                }
                            }
                        }
                    }
                },
                // Consumed, so that a screen shown inside does not leave room for the bars again.
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = margin, end = margin, bottom = 24.dp)
            ) {
                SettingsCategory.entries.forEach { content(it) }
            }
        }
    }

    ChoiceDialogs(choice, uiState, actions) { choice = Choice.NONE }
    // It opens when the file picker returns, which can be after the app has locked.
    if (uiState.importUri != null &&
        !LocalAppLocked.current
    ) {
        ImportDialog(actions.onImportConfirmed, actions.onImportDismissed)
    }
    if (uiState.isScreenLockMissing) {
        ScreenLockMissingDialog(actions.onSecuritySettingsClick, actions.onScreenLockMissingDismissed)
    }
}

@Composable
private fun CategorySettings(
    category: SettingsCategory,
    uiState: SettingsUiState,
    actions: SettingsActions,
    version: String,
    isDynamicColorAvailable: Boolean,
    open: (Choice) -> Unit
) {
    val rows = when (category) {
        SettingsCategory.APPEARANCE -> appearanceRows(uiState, actions, isDynamicColorAvailable, open)

        SettingsCategory.READING -> readingRows(uiState, actions, open)

        SettingsCategory.LIBRARY -> libraryRows(uiState, actions, open)

        // Two groups, each with its own heading.
        SettingsCategory.BACKUP -> {
            SettingsGroup(
                stringResource(R.string.settings_auto_backup),
                autoBackupRows(uiState.autoBackup, actions, open),
                Modifier.fillMaxWidth()
            )
            SettingsGroup(
                stringResource(R.string.settings_export_import),
                exportRows(uiState, actions),
                Modifier.fillMaxWidth()
            )
            return
        }

        SettingsCategory.SECURITY -> securityRows(uiState, actions, open)

        SettingsCategory.ABOUT -> aboutRows(actions, version)
    }
    SettingsGroup(stringResource(category.title), rows, Modifier.fillMaxWidth())
    if (category == SettingsCategory.LIBRARY && uiState.isScanning) {
        ScanProgress(uiState.scanProgress, Modifier.fillMaxWidth().padding(top = 8.dp))
    }
    if (category == SettingsCategory.SECURITY) {
        Text(
            text = stringResource(R.string.settings_app_lock_limit),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// How far along is only known while new folders are first read.
@Composable
private fun ScanProgress(progress: ImportProgress?, modifier: Modifier = Modifier) {
    if (progress == null || progress.isLooking) {
        LinearProgressIndicator(modifier, trackColor = LocalProgressTrack.current)
    } else {
        LinearProgressIndicator(
            progress = { progress.done.toFloat() / progress.total },
            modifier = modifier,
            trackColor = LocalProgressTrack.current
        )
    }
}

@Composable
private fun appearanceRows(
    uiState: SettingsUiState,
    actions: SettingsActions,
    isDynamicColorAvailable: Boolean,
    open: (Choice) -> Unit
): List<SettingRow> {
    val app = uiState.app
    val isDynamic = isDynamicColorAvailable && app.dynamicColor
    return listOf(
        SettingRow.Entry(
            stringResource(R.string.settings_theme),
            stringResource(app.themeMode.label()),
            onClick = { open(Choice.THEME) }
        ),
        SettingRow.Toggle(
            stringResource(R.string.settings_dynamic_color),
            isChecked = isDynamic,
            onChange = actions.onDynamicColorChanged,
            summary = stringResource(
                if (isDynamicColorAvailable) {
                    R.string.settings_dynamic_color_summary
                } else {
                    R.string.settings_dynamic_color_unavailable
                }
            ),
            isEnabled = isDynamicColorAvailable
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_contrast),
            stringResource(if (isDynamic) R.string.settings_contrast_dynamic else app.contrastLevel.label()),
            onClick = { open(Choice.CONTRAST) },
            isEnabled = !isDynamic
        )
    )
}

@Composable
private fun readingRows(uiState: SettingsUiState, actions: SettingsActions, open: (Choice) -> Unit) = listOf(
    SettingRow.Entry(
        stringResource(R.string.settings_reader_theme),
        stringResource(uiState.reader.theme.label()),
        onClick = { open(Choice.PAGE_THEME) }
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_font),
        stringResource(uiState.reader.font.label()),
        onClick = { open(Choice.FONT) }
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_layout),
        stringResource(uiState.reader.readingMode.label()),
        onClick = { open(Choice.LAYOUT) }
    ),
    SettingRow.Entry(
        stringResource(R.string.reader_controls),
        stringResource(R.string.reader_controls_summary),
        onClick = actions.onReaderControlsClick
    ),
    SettingRow.Entry(
        stringResource(R.string.toolbar_title),
        stringResource(R.string.toolbar_link_summary),
        onClick = actions.onToolbarClick
    ),
    SettingRow.Toggle(
        stringResource(R.string.settings_keep_screen_on),
        uiState.app.keepScreenOn,
        actions.onKeepScreenOnChanged
    )
)

@Composable
private fun libraryRows(uiState: SettingsUiState, actions: SettingsActions, open: (Choice) -> Unit): List<SettingRow> {
    val progress = uiState.scanProgress
    val rescanSummary = when {
        progress != null && progress.isLooking -> stringResource(R.string.library_looking)

        progress != null ->
            stringResource(R.string.settings_rescanning_count, progress.current, progress.total)

        uiState.isScanning -> stringResource(R.string.settings_rescanning)

        else -> stringResource(R.string.settings_rescan_summary)
    }
    return listOf(
        SettingRow.Toggle(
            stringResource(R.string.settings_continue_reading),
            uiState.app.continueReadingCarousel,
            actions.onContinueReadingCarouselChanged,
            summary = stringResource(R.string.settings_continue_reading_summary)
        ),
        SettingRow.Entry(
            stringResource(R.string.watched_folders_title),
            stringResource(R.string.settings_watched_folders_summary),
            onClick = actions.onWatchedFoldersClick
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_rescan),
            rescanSummary,
            onClick = actions.onRescanClick,
            isEnabled = !uiState.isScanning
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_missing_books),
            stringResource(uiState.app.missingBooksBehavior.label()),
            onClick = { open(Choice.MISSING_BOOKS) }
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_empty_library),
            stringResource(R.string.settings_empty_library_summary),
            onClick = { open(Choice.EMPTY_LIBRARY) },
            isEnabled = uiState.canEmptyLibrary
        )
    )
}

@Composable
private fun exportRows(uiState: SettingsUiState, actions: SettingsActions) = listOf(
    SettingRow.Entry(
        stringResource(R.string.settings_export),
        stringResource(R.string.settings_export_summary),
        onClick = actions.onExportClick,
        isEnabled = !uiState.isBackupRunning
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_import),
        stringResource(R.string.settings_import_summary),
        onClick = actions.onImportClick,
        isEnabled = !uiState.isBackupRunning
    )
)

@Composable
private fun autoBackupRows(state: AutoBackupState, actions: SettingsActions, open: (Choice) -> Unit): List<SettingRow> {
    val settings = state.settings
    val isOn = settings.isEnabled
    val isFolderLost = settings.folderUri != null && !state.isFolderUsable
    val hasFailed = isFolderLost || settings.lastResult in FAILED_RESULTS
    return listOf(
        SettingRow.Toggle(stringResource(R.string.settings_auto_backup), isOn, actions.onAutoBackupChanged),
        SettingRow.Entry(
            stringResource(R.string.settings_backup_folder),
            state.folderPath ?: stringResource(R.string.settings_backup_folder_none),
            onClick = actions.onBackupFolderClick,
            isEnabled = isOn
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_backup_frequency),
            stringResource(settings.frequency.label()),
            onClick = { open(Choice.BACKUP_FREQUENCY) },
            isEnabled = isOn
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_backups_kept),
            settings.backupsKept.toString(),
            onClick = { open(Choice.BACKUPS_KEPT) },
            isEnabled = isOn
        ),
        SettingRow.Entry(
            stringResource(R.string.settings_back_up_now),
            backupStatus(state, isFolderLost),
            onClick = actions.onBackUpNowClick,
            isEnabled = isOn && !state.isRunning,
            isError = isOn && !state.isRunning && hasFailed
        )
    )
}

@Composable
private fun backupStatus(state: AutoBackupState, isFolderLost: Boolean): String {
    val context = LocalContext.current
    fun date(time: Long, flags: Int) = DateUtils.formatDateTime(context, time, flags or DateUtils.FORMAT_ABBREV_MONTH)

    val settings = state.settings
    val failedAt = settings.lastRunAt
    val backedUpAt = settings.lastBackupAt
    return when {
        state.isRunning -> stringResource(R.string.settings_backing_up)

        isFolderLost || settings.lastResult == BackupRunResult.FOLDER_UNAVAILABLE ->
            stringResource(R.string.settings_backup_folder_lost)

        settings.lastResult == BackupRunResult.NOTHING_TO_BACK_UP -> stringResource(R.string.settings_backup_nothing)

        settings.lastResult == BackupRunResult.FAILED && failedAt != null ->
            stringResource(R.string.settings_backup_failed_on, date(failedAt, DateUtils.FORMAT_SHOW_DATE))

        backedUpAt != null -> stringResource(
            R.string.settings_backup_last,
            date(backedUpAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME)
        )

        else -> stringResource(R.string.settings_backup_never)
    }
}

@Composable
private fun securityRows(uiState: SettingsUiState, actions: SettingsActions, open: (Choice) -> Unit) = listOf(
    SettingRow.Toggle(
        stringResource(R.string.settings_app_lock),
        uiState.app.appLock,
        { actions.onAppLockClick() },
        summary = stringResource(R.string.settings_app_lock_summary)
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_lock_after),
        stringResource(uiState.app.appLockDelay.label()),
        onClick = { open(Choice.LOCK_DELAY) },
        isEnabled = uiState.app.appLock
    ),
    SettingRow.Toggle(
        stringResource(R.string.settings_block_screenshots),
        uiState.app.blockScreenshots,
        actions.onBlockScreenshotsChanged,
        summary = stringResource(R.string.settings_block_screenshots_summary)
    )
)

@Composable
private fun ScreenLockMissingDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_open_security)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.settings_no_screen_lock_title)) },
        text = { Text(stringResource(R.string.settings_no_screen_lock_body)) }
    )
}

private fun AppLockDelay.label() = when (this) {
    AppLockDelay.IMMEDIATELY -> R.string.lock_delay_immediately
    AppLockDelay.ONE_MINUTE -> R.string.lock_delay_one
    AppLockDelay.FIVE_MINUTES -> R.string.lock_delay_five
    AppLockDelay.FIFTEEN_MINUTES -> R.string.lock_delay_fifteen
}

@Composable
private fun aboutRows(actions: SettingsActions, version: String) = listOf(
    SettingRow.Entry(
        stringResource(R.string.settings_license),
        stringResource(R.string.settings_license_name),
        onClick = actions.onLicenseClick
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_source),
        stringResource(R.string.settings_source_summary),
        onClick = actions.onSourceClick
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_privacy),
        stringResource(R.string.settings_privacy_summary),
        onClick = actions.onPrivacyClick
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_support),
        stringResource(R.string.settings_support_summary),
        onClick = actions.onSupportClick
    ),
    SettingRow.Entry(
        stringResource(R.string.settings_author),
        stringResource(R.string.settings_author_name),
        onClick = actions.onAuthorClick
    ),
    SettingRow.Entry(stringResource(R.string.settings_version), version, onClick = actions.onVersionClick)
)

@Composable
private fun ChoiceDialogs(choice: Choice, uiState: SettingsUiState, actions: SettingsActions, onDismiss: () -> Unit) {
    when (choice) {
        Choice.NONE -> Unit

        Choice.THEME -> ChoiceDialog(
            stringResource(R.string.settings_theme),
            ThemeMode.entries,
            uiState.app.themeMode,
            { stringResource(it.label()) },
            actions.onThemeModeSelected,
            onDismiss
        )

        Choice.CONTRAST -> ChoiceDialog(
            stringResource(R.string.settings_contrast),
            ContrastLevel.entries,
            uiState.app.contrastLevel,
            { stringResource(it.label()) },
            actions.onContrastSelected,
            onDismiss
        )

        Choice.PAGE_THEME -> ChoiceDialog(
            stringResource(R.string.settings_reader_theme),
            ReaderTheme.entries,
            uiState.reader.theme,
            { stringResource(it.label()) },
            actions.onReaderThemeSelected,
            onDismiss
        )

        Choice.FONT -> ChoiceDialog(
            stringResource(R.string.settings_font),
            ReaderFont.entries,
            uiState.reader.font,
            { stringResource(it.label()) },
            actions.onFontSelected,
            onDismiss
        )

        Choice.LAYOUT -> ChoiceDialog(
            stringResource(R.string.settings_layout),
            ReadingMode.entries,
            uiState.reader.readingMode,
            { stringResource(it.label()) },
            actions.onReadingModeSelected,
            onDismiss
        )

        Choice.LOCK_DELAY -> ChoiceDialog(
            stringResource(R.string.settings_lock_after),
            AppLockDelay.entries,
            uiState.app.appLockDelay,
            { stringResource(it.label()) },
            actions.onAppLockDelaySelected,
            onDismiss
        )

        // Not over the lock screen.
        Choice.EMPTY_LIBRARY -> if (!LocalAppLocked.current) {
            EmptyLibraryDialog(
                canEmpty = uiState.canEmptyLibrary,
                onConfirm = actions.onEmptyLibraryConfirmed,
                onExport = actions.onExportClick,
                onDismiss = onDismiss
            )
        }

        Choice.MISSING_BOOKS -> ChoiceDialog(
            stringResource(R.string.settings_missing_books),
            MissingBooksBehavior.entries,
            uiState.app.missingBooksBehavior,
            { stringResource(it.label()) },
            actions.onMissingBooksSelected,
            onDismiss
        )

        Choice.BACKUP_FREQUENCY -> ChoiceDialog(
            stringResource(R.string.settings_backup_frequency),
            BackupFrequency.entries,
            uiState.autoBackup.settings.frequency,
            { stringResource(it.label()) },
            actions.onBackupFrequencySelected,
            onDismiss
        )

        Choice.BACKUPS_KEPT -> ChoiceDialog(
            stringResource(R.string.settings_backups_kept),
            BACKUPS_KEPT_OPTIONS,
            uiState.autoBackup.settings.backupsKept,
            { it.toString() },
            actions.onBackupsKeptSelected,
            onDismiss
        )
    }
}

@Composable
private fun EmptyLibraryDialog(
    // False while something is being added, which can begin with the dialog open.
    canEmpty: Boolean,
    onConfirm: () -> Unit,
    onExport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_empty_library_title)) },
        text = {
            Text(
                stringResource(R.string.settings_empty_library_body),
                Modifier.verticalScroll(rememberScrollState())
            )
        },
        // Stacked: the three do not fit in a row on a phone.
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onConfirm()
                    },
                    enabled = canEmpty,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.settings_empty_library)) }
                TextButton(
                    onClick = {
                        onDismiss()
                        onExport()
                    }
                ) { Text(stringResource(R.string.settings_export)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyLibraryDialogPreview() {
    SpineboundTheme { EmptyLibraryDialog(canEmpty = true, onConfirm = {}, onExport = {}, onDismiss = {}) }
}

@Composable
private fun EmptiedToast(isEmptied: Boolean, onShown: () -> Unit) {
    val context = LocalContext.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(isEmptied) {
        if (!isEmptied) return@LaunchedEffect
        context.toast(R.string.settings_library_emptied)
        currentOnShown()
    }
}

@Composable
private fun BackupRunNotice(result: BackupRunResult?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(result) {
        suspend fun failed(@StringRes message: Int) {
            hostState.showSnackbar(resources.getString(message), duration = SnackbarDuration.Short)
        }
        when (result ?: return@LaunchedEffect) {
            BackupRunResult.BACKED_UP -> context.toast(R.string.settings_backup_done)
            BackupRunResult.NOTHING_TO_BACK_UP -> context.toast(R.string.settings_backup_nothing)
            BackupRunResult.FOLDER_UNAVAILABLE -> failed(R.string.settings_backup_folder_lost)
            BackupRunResult.FAILED -> failed(R.string.settings_backup_run_failed)
        }
        currentOnShown()
    }
}

@Composable
private fun ScanResultToast(uiState: SettingsUiState, onShown: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(uiState.scanResult) {
        val result = uiState.scanResult ?: return@LaunchedEffect
        val message = if (result.isEmpty) {
            resources.getString(R.string.settings_rescan_nothing)
        } else {
            result.message(resources)
        }
        context.toast(message)
        currentOnShown()
    }
}

@Composable
private fun ImportDialog(onConfirm: (restoreSettings: Boolean) -> Unit, onDismiss: () -> Unit) {
    var restoreSettings by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_import)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_import_dialog_body), Modifier.padding(bottom = 8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = restoreSettings, role = Role.Checkbox) { restoreSettings = it },
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = restoreSettings, onCheckedChange = null)
                    Text(stringResource(R.string.settings_import_restore))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(restoreSettings) }) {
                Text(stringResource(R.string.settings_import_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun BackupSnackbar(
    uiState: SettingsUiState,
    hostState: SnackbarHostState,
    onShowAll: () -> Unit,
    onShown: () -> Unit
) {
    val resources = LocalResources.current
    val currentOnShowAll by rememberUpdatedState(onShowAll)
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(uiState.backupOutcome) {
        val result = uiState.backupOutcome ?: return@LaunchedEffect
        val message = when (result) {
            BackupOutcome.Exported -> resources.getString(R.string.settings_export_done)

            is BackupOutcome.Imported -> resources.getQuantityString(
                R.plurals.settings_import_done,
                result.books,
                result.books
            )

            BackupOutcome.NotABackup -> resources.getString(R.string.settings_import_not_backup)

            BackupOutcome.Failed -> resources.getString(R.string.settings_backup_failed)
        }
        if (uiState.importHidesBooks) {
            val pressed = hostState.showSnackbar(
                message = resources.getString(R.string.settings_import_hidden, message),
                actionLabel = resources.getString(R.string.settings_import_show_all),
                duration = SnackbarDuration.Long
            )
            if (pressed == SnackbarResult.ActionPerformed) currentOnShowAll()
        } else {
            hostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
        currentOnShown()
    }
}

@StringRes
internal fun BackupFrequency.label() = when (this) {
    BackupFrequency.DAILY -> R.string.settings_backup_daily
    BackupFrequency.WEEKLY -> R.string.settings_backup_weekly
    BackupFrequency.MONTHLY -> R.string.settings_backup_monthly
}

@StringRes
internal fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

@StringRes
internal fun ContrastLevel.label() = when (this) {
    ContrastLevel.STANDARD -> R.string.settings_contrast_standard
    ContrastLevel.MEDIUM -> R.string.settings_contrast_medium
    ContrastLevel.HIGH -> R.string.settings_contrast_high
}

@StringRes
internal fun ReaderTheme.label() = when (this) {
    ReaderTheme.AUTO -> R.string.display_theme_auto
    ReaderTheme.DAY -> R.string.display_theme_day
    ReaderTheme.SEPIA -> R.string.display_theme_sepia
    ReaderTheme.NIGHT -> R.string.display_theme_night
    ReaderTheme.CUSTOM -> R.string.display_theme_custom
}

@StringRes
internal fun ReaderFont.label() = when (this) {
    ReaderFont.PUBLISHER_DEFAULT -> R.string.display_font_publisher
    ReaderFont.SERIF -> R.string.display_font_serif
    ReaderFont.SANS_SERIF -> R.string.display_font_sans_serif
}

@StringRes
private fun ReadingMode.label() = when (this) {
    ReadingMode.PAGINATED -> R.string.display_paginated
    ReadingMode.SCROLL -> R.string.display_scroll
}

@StringRes
private fun MissingBooksBehavior.label() = when (this) {
    MissingBooksBehavior.KEEP -> R.string.settings_missing_keep
    MissingBooksBehavior.REMOVE -> R.string.settings_missing_hide
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 600)
@Composable
private fun SettingsScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        SettingsScreen(
            uiState = SettingsUiState(isLoading = false),
            actions = SettingsActions(),
            version = "1.0",
            isDynamicColorAvailable = true
        )
    }
}
