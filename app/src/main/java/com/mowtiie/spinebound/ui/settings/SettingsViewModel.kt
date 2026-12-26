package com.mowtiie.spinebound.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.spinebound.core.STOP_TIMEOUT_MILLIS
import com.mowtiie.spinebound.data.backup.AutoBackupRepository
import com.mowtiie.spinebound.data.backup.BackupRepository
import com.mowtiie.spinebound.data.backup.LibraryImportRunner
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.FolderRepository
import com.mowtiie.spinebound.data.repository.ImportRepository
import com.mowtiie.spinebound.data.security.AppLock
import com.mowtiie.spinebound.data.security.DeviceLock
import com.mowtiie.spinebound.domain.model.AppLockDelay
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BackupRunResult
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.domain.narrowedBy
import com.mowtiie.spinebound.domain.withoutHidden
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appPreferencesRepository: AppPreferencesRepository,
    private val readerPreferencesRepository: ReaderPreferencesRepository,
    private val importRepository: ImportRepository,
    private val backupRepository: BackupRepository,
    private val autoBackupRepository: AutoBackupRepository,
    folderRepository: FolderRepository,
    private val bookRepository: BookRepository,
    private val appLock: AppLock,
    private val libraryImport: LibraryImportRunner,
    private val deviceLock: DeviceLock
) : ViewModel() {
    private data class Scan(val isRunning: Boolean = false, val result: ImportSummary? = null)

    private data class Backup(
        val isRunning: Boolean = false,
        val outcome: BackupOutcome? = null,
        val hidesImported: Boolean = false
    )

    private val scan = MutableStateFlow(Scan())
    private val backup = MutableStateFlow(Backup())
    private val backupRunResult = MutableStateFlow<BackupRunResult?>(null)
    private val importUri = MutableStateFlow<String?>(null)
    private val isScreenLockMissing = MutableStateFlow(false)

    private val settingsState = combine(
        appPreferencesRepository.settings,
        readerPreferencesRepository.settings,
        scan,
        importRepository.state,
        backup
    ) { app, reader, scan, importState, backup ->
        SettingsUiState(
            isLoading = false,
            app = app,
            reader = reader,
            isScanning = scan.isRunning,
            scanProgress = importState.progress.takeIf { scan.isRunning },
            scanResult = scan.result,
            isBackupRunning = backup.isRunning,
            backupOutcome = backup.outcome,
            importHidesBooks = backup.hidesImported
        )
    }

    private val autoBackup = combine(autoBackupRepository.state, backupRunResult, ::Pair)

    private val dialogs = combine(importUri, isScreenLockMissing, ::Pair)

    val uiState: StateFlow<SettingsUiState> =
        combine(settingsState, autoBackup, folderRepository.observe(), dialogs) { state, auto, folders, dialogs ->
            state.copy(
                autoBackup = auto.first,
                backupRunResult = auto.second,
                folderCount = folders.size,
                importUri = dialogs.first,
                isScreenLockMissing = dialogs.second
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    init {
        observeLibraryImport()
    }

    fun onThemeModeSelected(mode: ThemeMode) = app { setThemeMode(mode) }

    fun onDynamicColorChanged(enabled: Boolean) = app { setDynamicColor(enabled) }

    fun onContrastSelected(level: ContrastLevel) = app { setContrastLevel(level) }

    fun onReaderThemeSelected(theme: ReaderTheme) = reader { setTheme(theme) }

    fun onFontSelected(font: ReaderFont) = reader { setFont(font) }

    fun onReadingModeSelected(mode: ReadingMode) = reader { setReadingMode(mode) }

    fun onKeepScreenOnChanged(enabled: Boolean) = app { setKeepScreenOn(enabled) }

    fun onContinueReadingCarouselChanged(enabled: Boolean) = app { setContinueReadingCarousel(enabled) }

    fun onMissingBooksSelected(behavior: MissingBooksBehavior) = app { setMissingBooksBehavior(behavior) }

    // Whether to ask for the device's unlock, which turning the lock on or off takes.
    fun onAppLockRequested(): Boolean {
        if (deviceLock.isSet) return true
        isScreenLockMissing.value = true
        return false
    }

    fun onAppLockConfirmed() = app {
        val enabled = !settings.first().appLock
        // Before it is on, so that the person who just unlocked is not asked again.
        appLock.unlock()
        setAppLock(enabled)
    }

    fun onScreenLockMissingDismissed() {
        isScreenLockMissing.value = false
    }

    fun onAppLockDelaySelected(delay: AppLockDelay) = app { setAppLockDelay(delay) }

    fun onBlockScreenshotsChanged(enabled: Boolean) = app { setBlockScreenshots(enabled) }

    fun onRescanClick() {
        if (scan.value.isRunning) return
        scan.value = Scan(isRunning = true)
        // A summary left over from elsewhere is not what this scan found.
        importRepository.consumeSummary()
        viewModelScope.launch {
            importRepository.scanNow()
            // Taken here so that the library does not announce it again.
            val result = importRepository.state.value.summary ?: ImportSummary()
            importRepository.consumeSummary()
            scan.value = Scan(result = result)
        }
    }

    fun onScanResultShown() = scan.update { it.copy(result = null) }

    fun onExportPicked(uri: String) = runBackup { backupRepository.export(uri) }

    // Asked about first, since the file's settings would replace the ones here.
    fun onImportPicked(uri: String) {
        importUri.value = uri
    }

    fun onImportDismissed() {
        importUri.value = null
    }

    fun onImportConfirmed(restoreSettings: Boolean) {
        val uri = importUri.value ?: return
        importUri.value = null
        if (!backup.value.isRunning) libraryImport.start(uri, restoreSettings)
    }

    fun onBackupOutcomeShown() = backup.update { it.copy(outcome = null) }

    fun onShowAllBooksClick() = app {
        val grouping = settings.first().libraryGroup
        setLibraryFilters(emptySet())
        setLibraryFavoritesOnly(false)
        setLibraryGroup(grouping?.copy(value = null))
        setMissingBooksBehavior(MissingBooksBehavior.KEEP)
    }

    private suspend fun isAnyHidden(ids: Set<Long>): Boolean {
        if (ids.isEmpty()) return false
        val settings = appPreferencesRepository.settings.first()
        val shown = bookRepository.observeBooks().first().withoutHidden(settings).narrowedBy(settings)
        return !shown.map { it.id }.toSet().containsAll(ids)
    }

    // Turning it on without a usable folder goes through onBackupFolderPicked instead.
    fun onAutoBackupChanged(enabled: Boolean) = autoBackup { setEnabled(enabled) }

    fun onBackupFolderPicked(uri: String) = autoBackup {
        if (!chooseFolder(uri)) backupRunResult.value = BackupRunResult.FOLDER_UNAVAILABLE
    }

    fun onBackupFrequencySelected(frequency: BackupFrequency) = autoBackup { setFrequency(frequency) }

    fun onBackupsKeptSelected(count: Int) = autoBackup { setBackupsKept(count) }

    fun onBackUpNowClick() = autoBackup { backupRunResult.value = backUpNow() }

    fun onBackupRunResultShown() {
        backupRunResult.value = null
    }

    private fun autoBackup(work: suspend AutoBackupRepository.() -> Unit) {
        viewModelScope.launch { autoBackupRepository.work() }
    }

    private fun runBackup(work: suspend () -> BackupOutcome) {
        if (backup.value.isRunning) return
        backup.value = Backup(isRunning = true)
        viewModelScope.launch { backup.value = Backup(outcome = work()) }
    }

    // Also picks up an import begun before this screen was left.
    private fun observeLibraryImport() {
        viewModelScope.launch {
            libraryImport.state.collect { import ->
                val outcome = import.outcome
                if (import.isRunning) {
                    backup.value = Backup(isRunning = true)
                } else if (outcome != null) {
                    val hides = outcome is BackupOutcome.Imported && isAnyHidden(outcome.bookIds)
                    libraryImport.consumeOutcome()
                    backup.value = Backup(outcome = outcome, hidesImported = hides)
                }
            }
        }
    }

    private fun app(write: suspend AppPreferencesRepository.() -> Unit) {
        viewModelScope.launch { appPreferencesRepository.write() }
    }

    private fun reader(write: suspend ReaderPreferencesRepository.() -> Unit) {
        viewModelScope.launch { readerPreferencesRepository.write() }
    }
}
