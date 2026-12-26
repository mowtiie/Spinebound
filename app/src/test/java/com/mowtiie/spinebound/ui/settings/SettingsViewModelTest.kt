package com.mowtiie.spinebound.ui.settings

import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.data.backup.LibraryImportRunner
import com.mowtiie.spinebound.data.importer.ImportTracker
import com.mowtiie.spinebound.data.security.AppLock
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BackupRunResult
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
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
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeDeviceLock
import com.mowtiie.spinebound.fake.FakeFolderRepository
import com.mowtiie.spinebound.fake.FakeImportKeepAlive
import com.mowtiie.spinebound.fake.FakeImportRepository
import com.mowtiie.spinebound.fake.FakeReaderPreferencesRepository
import com.mowtiie.spinebound.fake.testBook
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
    private val books = FakeBookRepository()
    private val reader = FakeReaderPreferencesRepository()
    private val imports = FakeImportRepository()
    private val backups = FakeBackupRepository()
    private val autoBackups = FakeAutoBackupRepository()
    private val folders = FakeFolderRepository().apply { folders.tryEmit(emptyList()) }

    private val appLock = AppLock { 0L }
    private val deviceLock = FakeDeviceLock()
    private val libraryImport by lazy {
        LibraryImportRunner(backups, ImportTracker(), FakeImportKeepAlive(), CoroutineScope(Dispatchers.Unconfined))
    }

    private suspend fun TestScope.loadedViewModel(): SettingsViewModel {
        val viewModel =
            SettingsViewModel(
                app, reader, imports, backups, autoBackups, folders, books, appLock, libraryImport, deviceLock
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        app.emit(AppSettings())
        return viewModel
    }

    @Test
    fun `the app lock turns on once the device is unlocked, leaving the app open`() = runTest {
        val viewModel = loadedViewModel()
        assertTrue(viewModel.onAppLockRequested())

        viewModel.onAppLockConfirmed()

        assertTrue(viewModel.uiState.value.app.appLock)
        assertFalse(appLock.isLocked.value)

        viewModel.onAppLockConfirmed()

        assertFalse(viewModel.uiState.value.app.appLock)
    }

    @Test
    fun `without a screen lock the app lock is not asked for, and it says why`() = runTest {
        deviceLock.isSet = false
        val viewModel = loadedViewModel()

        assertFalse(viewModel.onAppLockRequested())
        assertTrue(viewModel.uiState.value.isScreenLockMissing)

        viewModel.onScreenLockMissingDismissed()

        assertFalse(viewModel.uiState.value.isScreenLockMissing)
    }

    @Test
    fun `is loading until the settings are read, then shows them`() = runTest {
        assertTrue(
            SettingsViewModel(
                app, reader, imports, backups, autoBackups, folders, books, appLock, libraryImport, deviceLock
            ).uiState.value.isLoading
        )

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
        assertEquals("content://backup", viewModel.uiState.value.importUri)
        viewModel.onImportConfirmed(restoreSettings = true)
        assertEquals(null, viewModel.uiState.value.importUri)

        assertEquals(BackupOutcome.Imported(2, 3), viewModel.uiState.value.backupOutcome)
        assertEquals(listOf("export content://backup", "import content://backup with settings"), backups.calls)
        viewModel.onBackupOutcomeShown()
        assertEquals(null, viewModel.uiState.value.backupOutcome)
    }

    @Test
    fun `an import finished while Settings was closed is reported when it is opened`() = runTest {
        backups.outcome = BackupOutcome.Imported(books = 2, bookmarks = 0)
        libraryImport.start("content://backup", restoreSettings = false)

        val viewModel = loadedViewModel()

        assertEquals(BackupOutcome.Imported(2, 0), viewModel.uiState.value.backupOutcome)
        assertEquals(null, libraryImport.state.value.outcome)
    }

    @Test
    fun `an empty library cannot be emptied, nor one an import is filling`() = runTest {
        books.emit(emptyList())
        val viewModel = loadedViewModel()
        assertFalse(viewModel.uiState.value.canEmptyLibrary)

        books.emit(listOf(testBook(1)))
        assertTrue(viewModel.uiState.value.canEmptyLibrary)

        imports.isBusy.value = true
        assertFalse(viewModel.uiState.value.canEmptyLibrary)
        viewModel.onEmptyLibraryConfirmed()
        assertFalse("emptyLibrary" in books.calls)
    }

    @Test
    fun `emptying clears what would hide the next books, and says so`() = runTest {
        val viewModel = loadedViewModel()
        app.setLibraryFavoritesOnly(true)

        viewModel.onEmptyLibraryConfirmed()

        assertTrue("emptyLibrary" in books.calls)
        assertFalse(app.settings.first().libraryFavoritesOnly)
        assertTrue(viewModel.uiState.value.isLibraryEmptied)
        viewModel.onLibraryEmptiedShown()
        assertFalse(viewModel.uiState.value.isLibraryEmptied)
    }

    @Test
    fun `a dismissed import does nothing`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onImportPicked("content://backup")
        viewModel.onImportDismissed()

        assertEquals(null, viewModel.uiState.value.importUri)
        assertTrue(backups.calls.isEmpty())
    }

    @Test
    fun `an import whose books the filters hide says so, and Show all brings them back`() = runTest {
        val viewModel = loadedViewModel()
        app.emit(
            AppSettings(
                libraryFilters = setOf(BookStatus.FINISHED),
                libraryFavoritesOnly = true,
                libraryGroup = GroupLevel(GroupField.SERIES, "The Saga"),
                missingBooksBehavior = MissingBooksBehavior.REMOVE
            )
        )
        books.emit(listOf(book(id = 1)))
        backups.outcome = BackupOutcome.Imported(books = 1, bookmarks = 0, bookIds = setOf(1))

        viewModel.onImportPicked("content://backup")
        viewModel.onImportConfirmed(restoreSettings = false)

        assertTrue(viewModel.uiState.value.importHidesBooks)
        viewModel.onShowAllBooksClick()
        val settings = viewModel.uiState.value.app
        assertEquals(emptySet<BookStatus>(), settings.libraryFilters)
        assertEquals(false, settings.libraryFavoritesOnly)
        assertEquals(GroupLevel(GroupField.SERIES), settings.libraryGroup)
        assertEquals(MissingBooksBehavior.KEEP, settings.missingBooksBehavior)
    }

    private fun book(id: Long) = Book(
        id = id,
        uri = "content://books/$id",
        title = "Emma",
        author = null,
        description = null,
        publisher = null,
        language = null,
        coverPath = null,
        fileSize = 1,
        addedAt = 1,
        lastOpenedAt = null,
        progression = 0f,
        locator = null,
        isFinished = false,
        isMissing = true,
        folderId = null
    )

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
