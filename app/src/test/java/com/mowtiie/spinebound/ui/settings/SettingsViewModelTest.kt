package com.mowtiie.spinebound.ui.settings

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BackupRunResult
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportState
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeAutoBackupRepository
import com.mowtiie.spinebound.fake.FakeBackupRepository
import com.mowtiie.spinebound.fake.FakeImportRepository
import com.mowtiie.spinebound.fake.FakeReaderPreferencesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app = FakeAppPreferencesRepository()
    private val reader = FakeReaderPreferencesRepository()
    private val imports = FakeImportRepository()
    private val backups = FakeBackupRepository()
    private val autoBackups = FakeAutoBackupRepository()

    private suspend fun TestScope.loadedViewModel(): SettingsViewModel {
        val viewModel = SettingsViewModel(app, reader, imports, backups, autoBackups)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        app.emit(AppSettings())
        return viewModel
    }

    @Test
    fun `is loading until the settings are read, then shows them`() = runTest {
        assertTrue(SettingsViewModel(app, reader, imports, backups, autoBackups).uiState.value.isLoading)

        val state = loadedViewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(AppSettings(), state.app)
        assertEquals(ReaderSettings(), state.reader)
    }

    @Test
    fun `each choice and switch is stored`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onThemeModeSelected(ThemeMode.DARK)
        viewModel.onDynamicColorChanged(false)
        viewModel.onContrastSelected(ContrastLevel.HIGH)
        viewModel.onTapZonesChanged(false)
        viewModel.onVolumeKeysChanged(true)
        viewModel.onKeepScreenOnChanged(false)
        viewModel.onContinueReadingCarouselChanged(true)
        viewModel.onMissingBooksSelected(MissingBooksBehavior.REMOVE)
        viewModel.onReaderThemeSelected(ReaderTheme.SEPIA)
        viewModel.onFontSelected(ReaderFont.SERIF)
        viewModel.onReadingModeSelected(ReadingMode.SCROLL)

        val state = viewModel.uiState.value
        assertEquals(
            AppSettings(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                contrastLevel = ContrastLevel.HIGH,
                tapZonesEnabled = false,
                volumeKeysTurnPages = true,
                keepScreenOn = false,
                continueReadingCarousel = true,
                missingBooksBehavior = MissingBooksBehavior.REMOVE
            ),
            state.app
        )
        assertEquals(
            ReaderSettings(theme = ReaderTheme.SEPIA, font = ReaderFont.SERIF, readingMode = ReadingMode.SCROLL),
            state.reader
        )
    }

    @Test
    fun `a rescan shows progress, then what it came to, once`() = runTest {
        val viewModel = loadedViewModel()
        imports.state.value = ImportState(summary = ImportSummary(added = 9))

        viewModel.onRescanClick()
        viewModel.onRescanClick()
        imports.state.value = ImportState(progress = ImportProgress(1, 3))
        assertTrue(viewModel.uiState.value.isScanning)
        assertEquals(ImportProgress(1, 3), viewModel.uiState.value.scanProgress)

        imports.state.value = ImportState(summary = ImportSummary(added = 3))
        imports.scan.complete(Unit)

        assertEquals(listOf("consume", "scan", "consume"), imports.calls)
        assertFalse(viewModel.uiState.value.isScanning)
        assertEquals(ImportSummary(added = 3), viewModel.uiState.value.scanResult)

        viewModel.onScanResultShown()
        assertNull(viewModel.uiState.value.scanResult)
    }

    @Test
    fun `a rescan that finds nothing still says so`() = runTest {
        val viewModel = loadedViewModel()
        imports.scan = CompletableDeferred(Unit)

        viewModel.onRescanClick()

        assertEquals(ImportSummary(), viewModel.uiState.value.scanResult)
    }

    @Test
    fun `the license is rejoined into paragraphs`() {
        val text = "   TITLE\r\n  Version 3\r\n\r\n  Everyone is permitted\r\nto copy.\n\n\n"

        assertEquals(listOf("TITLE Version 3", "Everyone is permitted to copy."), text.toParagraphs())
    }

    @Test
    fun `export and import pass the picked file on and report how it went once`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onExportPicked("content://backup")
        assertEquals(BackupOutcome.Exported, viewModel.uiState.value.backupOutcome)
        viewModel.onBackupOutcomeShown()

        backups.outcome = BackupOutcome.Imported(books = 2, bookmarks = 3)
        viewModel.onImportPicked("content://backup")

        assertEquals(BackupOutcome.Imported(2, 3), viewModel.uiState.value.backupOutcome)
        assertEquals(listOf("export content://backup", "import content://backup"), backups.calls)
        viewModel.onBackupOutcomeShown()
        assertEquals(null, viewModel.uiState.value.backupOutcome)
    }

    @Test
    fun `automatic backup changes are passed on and shown`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onBackupFolderPicked("tree:backups")
        viewModel.onBackupFrequencySelected(BackupFrequency.DAILY)
        viewModel.onBackupsKeptSelected(10)

        val settings = viewModel.uiState.value.autoBackup.settings
        assertTrue(settings.isEnabled)
        assertEquals(BackupFrequency.DAILY, settings.frequency)
        assertEquals(10, settings.backupsKept)
    }

    @Test
    fun `back up now reports how it went until shown`() = runTest {
        val viewModel = loadedViewModel()
        autoBackups.result = BackupRunResult.FAILED

        viewModel.onBackUpNowClick()
        assertEquals(BackupRunResult.FAILED, viewModel.uiState.value.backupRunResult)

        viewModel.onBackupRunResultShown()
        assertNull(viewModel.uiState.value.backupRunResult)
    }

    @Test
    fun `a folder that cannot be used is reported`() = runTest {
        val viewModel = loadedViewModel()
        autoBackups.isFolderAccepted = false

        viewModel.onBackupFolderPicked("tree:backups")

        assertEquals(BackupRunResult.FOLDER_UNAVAILABLE, viewModel.uiState.value.backupRunResult)
        assertFalse(viewModel.uiState.value.autoBackup.settings.isEnabled)
    }
}
