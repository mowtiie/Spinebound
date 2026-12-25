package com.mowtiie.spinebound.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.importer.COVER_PENDING
import com.mowtiie.spinebound.data.importer.ImportOutcome
import com.mowtiie.spinebound.data.importer.ImporterTest
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.DefaultAppPreferencesRepository
import com.mowtiie.spinebound.data.repository.CLEARED_SERIES_INDEX
import com.mowtiie.spinebound.data.repository.DefaultHighlightRepository
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.BuiltInLook
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.DEFAULT_STATUS_HOLD
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.STATUS_HOLD_COUNT
import com.mowtiie.spinebound.domain.model.SavedLook
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.domain.model.TapZonePreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.domain.model.ToolbarItem
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeAutoBackupScheduler
import com.mowtiie.spinebound.fake.FakeBackupPreferencesRepository
import com.mowtiie.spinebound.fake.FakeReaderPreferencesRepository
import java.io.File
import java.lang.reflect.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupRepositoryTest : ImporterTest() {
    private class FakeBackupFiles : BackupFiles {
        val written = mutableMapOf<String, String>()

        override suspend fun write(uri: String, text: String): Boolean {
            if (uri.startsWith("readonly:")) return false
            written[uri] = text
            return true
        }

        override suspend fun read(uri: String): String? = written[uri]

        override suspend fun list(treeUri: String): List<BackupDocument>? = null

        override suspend fun create(treeUri: String, name: String, text: String): Boolean = false

        override suspend fun delete(uri: String) = Unit
    }

    @get:Rule
    val folder = TemporaryFolder()

    private val files = FakeBackupFiles()
    private val appPreferences = FakeAppPreferencesRepository()
    private val readerPreferences = FakeReaderPreferencesRepository()
    private val backupPreferences = FakeBackupPreferencesRepository()
    private val scheduler = FakeAutoBackupScheduler()
    private lateinit var repository: BackupRepository

    @Before
    fun createRepository() {
        repository = repositoryWith(appPreferences)
    }

    private fun repositoryWith(appPreferences: AppPreferencesRepository) = DefaultBackupRepository(
        database,
        database.bookDao(),
        database.bookEditsDao(),
        database.bookmarkDao(),
        database.highlightDao(),
        appPreferences,
        readerPreferences,
        backupPreferences,
        scheduler,
        documents,
        files,
        Clock(),
        lock,
        Dispatchers.Unconfined
    )

    private suspend fun bookmarks() = database.bookmarkDao().getAll()

    private suspend fun BackupRepository.import(uri: String) = import(uri, restoreSettings = true)

    // Which books were taken in is left out, as their ids are the database's choice.
    private fun BackupOutcome.counts() = if (this is BackupOutcome.Imported) copy(bookIds = emptySet()) else this

    // Bookmarks go with their books.
    private suspend fun clearLibrary() = books().forEach { database.bookDao().delete(it) }

    private suspend fun readBook(title: String, openedAt: Long, progression: Float) {
        val book = books().single { it.title == title }
        database.bookDao().updatePosition(book.id, locator(progression), progression, openedAt)
    }

    @Test
    fun `a library exported and imported into an empty one comes back as missing books with their places`() = runTest {
        appPreferences.emit(AppSettings(librarySort = BookSort.TITLE, libraryFilters = setOf(BookStatus.READING)))
        readerPreferences.setTheme(ReaderTheme.SEPIA)
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        readBook("Emma", openedAt = 50, progression = 0.4f)
        val emma = books().single()
        database.bookmarkDao().insert(bookmark(emma.id, 0.3f).copy(note = "Read again"))
        assertEquals(BackupOutcome.Exported, repository.export("file:backup"))

        // A new device: the same file is not known yet, and the settings are the defaults.
        clearLibrary()
        appPreferences.emit(AppSettings())
        readerPreferences.resetToDefaults()

        assertEquals(BackupOutcome.Imported(books = 1, bookmarks = 1), repository.import("file:backup").counts())

        val restored = books().single()
        assertEquals("Emma", restored.title)
        assertTrue(restored.isMissing)
        assertEquals(COVER_PENDING, restored.coverPath)
        assertEquals(0.4f, restored.progression)
        assertEquals(50L, restored.lastOpenedAt)
        assertEquals("Read again", bookmarks().single().note)
        assertEquals(BookSort.TITLE, appPreferences.settings.first().librarySort)
        assertEquals(setOf(BookStatus.READING), appPreferences.settings.first().libraryFilters)
        assertEquals(ReaderTheme.SEPIA, readerPreferences.settings.value.theme)
    }

    @Test
    fun `an imported missing book relinks when its file is added, keeping its place and bookmarks`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        readBook("Emma", openedAt = 50, progression = 0.4f)
        database.bookmarkDao().insert(bookmark(books().single().id))
        repository.export("file:backup")
        clearLibrary()
        repository.import("file:backup")

        // Picked again on the new device, under another name.
        val outcome = importer.import(epub("picker:new-place", title = "Emma"), folderId = null)

        assertEquals(ImportOutcome.RELINKED, outcome)
        val relinked = books().single()
        assertFalse(relinked.isMissing)
        assertEquals("picker:new-place", relinked.uri)
        assertEquals(0.4f, relinked.progression)
        assertEquals(1, bookmarks().size)
    }

    @Test
    fun `importing into a library that has the book merges it, and importing twice adds nothing twice`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        readBook("Emma", openedAt = 50, progression = 0.6f)
        database.bookmarkDao().insert(bookmark(books().single().id, 0.6f))
        repository.export("file:backup")
        // Since the export: read back to an earlier spot, and a new bookmark.
        readBook("Emma", openedAt = 40, progression = 0.2f)
        database.bookmarkDao().insert(bookmark(books().single().id, 0.1f).copy(createdAt = 2))

        repository.import("file:backup")
        val outcome = repository.import("file:backup")

        assertEquals(BackupOutcome.Imported(books = 1, bookmarks = 0), outcome.counts())
        val book = books().single()
        assertFalse(book.isMissing)
        // The backup's place was the newer one.
        assertEquals(0.6f, book.progression)
        assertEquals(2, bookmarks().size)
    }

    @Test
    fun `a newer place in the library is kept, and finished in either copy stays finished`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        readBook("Emma", openedAt = 10, progression = 0.2f)
        database.bookDao().setFinished(books().map { it.id }, true)
        repository.export("file:backup")
        database.bookDao().setFinished(books().map { it.id }, false)
        readBook("Emma", openedAt = 90, progression = 0.8f)

        repository.import("file:backup")

        val book = books().single()
        assertEquals(0.8f, book.progression)
        assertTrue(book.isFinished)
    }

    @Test
    fun `favorites and ratings come back, a rating already given here is kept, and a bad one is dropped`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        importer.import(epub("picker:dracula", title = "Dracula"), folderId = null)
        val ids = books().associate { it.title to it.id }
        database.bookDao().setFavorite(listOf(ids.getValue("Emma")), true)
        database.bookDao().setRating(listOf(ids.getValue("Emma")), 4)
        database.bookDao().setRating(listOf(ids.getValue("Dracula")), 5)
        repository.export("file:backup")
        database.bookDao().setFavorite(listOf(ids.getValue("Emma")), false)
        database.bookDao().setRating(listOf(ids.getValue("Emma")), null)
        database.bookDao().setRating(listOf(ids.getValue("Dracula")), 2)

        repository.import("file:backup")

        val emma = books().first { it.title == "Emma" }
        assertTrue(emma.isFavorite)
        assertEquals(4, emma.rating)
        // Rated here already, so the file does not replace it.
        assertEquals(2, books().first { it.title == "Dracula" }.rating)

        files.written["file:bad"] = files.written.getValue("file:backup").replace("\"rating\": 4", "\"rating\": 99")
        database.bookDao().setRating(listOf(ids.getValue("Emma")), null)
        repository.import("file:bad")
        assertEquals(5, books().first { it.title == "Emma" }.rating)
    }

    @Test
    fun `highlights come back with their note, and are not marked twice`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        val bookId = books().single().id
        val highlights = DefaultHighlightRepository(database.highlightDao(), Clock())
        highlights.add(
            bookId,
            locator(0.3f),
            "Some words",
            HighlightColor.GREEN,
            "Remember",
            HighlightStyle.STRIKETHROUGH
        )
        repository.export("file:backup")
        database.highlightDao().deleteByIds(database.highlightDao().getAll().map { it.id })

        repository.import("file:backup")
        repository.import("file:backup")

        val restored = highlights.observe(bookId).first().single()
        assertEquals("Some words", restored.text)
        assertEquals(HighlightColor.GREEN, restored.color)
        assertEquals(HighlightStyle.STRIKETHROUGH, restored.style)
        assertEquals("Remember", restored.note)
    }

    @Test
    fun `the file says what it is, so another kind of file is refused`() = runTest {
        appPreferences.emit(AppSettings())
        repository.export("file:backup")

        val text = files.written.getValue("file:backup")

        assertTrue(text.contains("\"format\": \"spinebound-library\""))
        assertTrue(text.contains("\"version\": 1"))
        files.written["file:lookalike"] = """{"exportedAt":1,"app":{},"reader":{},"books":[]}"""
        assertEquals(BackupOutcome.NotABackup, repository.import("file:lookalike"))
    }

    @Test
    fun `a file that is not a backup, or cannot be read or written, changes nothing`() = runTest {
        appPreferences.emit(AppSettings())
        files.written["file:notes"] = "Just some notes"
        files.written["file:other"] = """{"format":"something-else","version":1}"""
        files.written["file:future"] =
            """{"format":"spinebound-library","version":99,"exportedAt":1,"app":{},"reader":{},"books":[]}"""

        assertEquals(BackupOutcome.NotABackup, repository.import("file:notes"))
        assertEquals(BackupOutcome.NotABackup, repository.import("file:other"))
        assertEquals(BackupOutcome.NotABackup, repository.import("file:future"))
        assertEquals(BackupOutcome.Failed, repository.import("file:absent"))
        assertEquals(BackupOutcome.Failed, repository.export("readonly:backup"))
        assertTrue(books().isEmpty())
    }

    private fun backupOf(
        vararg books: BookBackup,
        app: AppSettingsBackup = AppSettingsBackup(),
        fontSize: Float? = null
    ) = Json.encodeToString(
        LibraryBackup(
            format = LibraryBackup.FORMAT,
            version = LibraryBackup.VERSION,
            exportedAt = 1,
            app = app,
            reader = ReaderSettingsBackup(fontSize = fontSize),
            books = books.toList()
        )
    )

    private fun emmaBackup(
        lastOpenedAt: Long? = null,
        locator: String? = null,
        progression: Float = 0f,
        bookmarks: List<BookmarkBackup> = emptyList()
    ) = BookBackup(
        uri = "picker:emma",
        title = "Emma",
        author = "George Eliot",
        fileSize = 100,
        addedAt = 1,
        lastOpenedAt = lastOpenedAt,
        progression = progression,
        locator = locator,
        bookmarks = bookmarks
    )

    @Test
    fun `a book removed here is not brought back by an import`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        database.bookDao().setRemoved(books().map { it.id }, true)
        files.written["file:backup"] = backupOf(emmaBackup())

        assertEquals(BackupOutcome.Imported(books = 0, bookmarks = 0), repository.import("file:backup").counts())

        assertTrue(books().single().isRemoved)
    }

    @Test
    fun `a book listed twice in one file gets its bookmarks once`() = runTest {
        appPreferences.emit(AppSettings())
        val mark = BookmarkBackup(locator(0.3f).toJSON().toString(), progression = 0.3f, createdAt = 5)
        files.written["file:backup"] =
            backupOf(emmaBackup(bookmarks = listOf(mark)), emmaBackup(bookmarks = listOf(mark)))

        repository.import("file:backup")

        assertEquals(1, books().size)
        assertEquals(1, bookmarks().size)
    }

    @Test
    fun `a newer date without a usable place keeps the place already here`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        readBook("Emma", openedAt = 10, progression = 0.5f)
        files.written["file:backup"] = backupOf(emmaBackup(lastOpenedAt = 99, locator = "not json", progression = 0.9f))

        repository.import("file:backup")

        val book = books().single()
        assertEquals(0.5f, book.progression)
        assertEquals(10L, book.lastOpenedAt)
    }

    @Test
    fun `impossible numbers are not stored, and filters and missing books are restored`() = runTest {
        appPreferences.emit(AppSettings())
        val hiding = AppSettingsBackup(missingBooksBehavior = "REMOVE", libraryFilters = listOf("FINISHED"))
        files.written["file:backup"] = backupOf(emmaBackup(progression = 5f), app = hiding, fontSize = 50f)

        repository.import("file:backup")

        assertEquals(1f, books().single().progression)
        assertEquals(MAX_FONT_SIZE, readerPreferences.settings.value.fontSize)
        val settings = appPreferences.settings.first()
        assertEquals(MissingBooksBehavior.REMOVE, settings.missingBooksBehavior)
        assertEquals(setOf(BookStatus.FINISHED), settings.libraryFilters)
    }

    // Every property is set away from its default, so one added later and left out of the backup fails here.
    @Test
    fun `every preference comes back from an export`() = runTest {
        val app = AppSettings(
            themeMode = ThemeMode.DARK,
            dynamicColor = true,
            contrastLevel = ContrastLevel.HIGH,
            librarySort = BookSort.TITLE,
            librarySortDirection = SortDirection.ASCENDING,
            historySort = HistorySort.TITLE,
            historySortDirection = SortDirection.ASCENDING,
            libraryLayout = LibraryLayout.LIST,
            libraryFilters = setOf(BookStatus.READING),
            libraryFavoritesOnly = true,
            libraryGroup = GroupLevel(GroupField.SERIES, "The Saga"),
            continueReadingCarousel = true,
            showsCoverProgress = false,
            keepScreenOn = false,
            tapZones = TapZonePreset.ONE_HAND.zones,
            swipeUpAction = ReaderAction.BOOKMARK,
            swipeDownAction = ReaderAction.CONTENTS,
            volumeUpAction = ReaderAction.PREVIOUS_PAGE,
            volumeDownAction = ReaderAction.NEXT_PAGE,
            statusHoldActions = DEFAULT_STATUS_HOLD.reversed(),
            autoScrollSpeed = 7,
            readAloudSpeed = 1.5f,
            readAloudPitch = 0.75f,
            readAloudVoices = mapOf("en" to "en-gb-x-rjs-local"),
            toolbarItems = listOf(ToolbarItem.SEARCH, ToolbarItem.READ_ALOUD),
            reversedContentsTabs = setOf(ContentsTab.BOOKMARKS),
            isRailExpanded = true,
            missingBooksBehavior = MissingBooksBehavior.REMOVE
        )
        val reader = ReaderSettings(
            theme = ReaderTheme.SEPIA,
            fontSize = 1.4f,
            font = ReaderFont.SERIF,
            lineSpacing = 1.6f,
            letterSpacing = 0.1f,
            paragraphSpacing = 0.4f,
            paragraphIndent = 0.6f,
            fontWeight = 500f,
            sideMargin = 1.5f,
            verticalMargin = 24f,
            hyphenation = true,
            textAlignment = TextAlignment.JUSTIFIED,
            readingMode = ReadingMode.SCROLL,
            publisherStyles = false,
            highlightColor = HighlightColor.entries.last(),
            highlightStyle = HighlightStyle.entries.last(),
            textColor = 0xFF101010.toInt(),
            pageColor = 0xFFEEEEEE.toInt(),
            savedLooks = listOf(SavedLook("Mine", BuiltInLook.PAPERBACK.style)),
            statusBar = true,
            statusItems = setOf(StatusItem.CLOCK),
            brightness = 0.5f,
            brightnessSwipe = true,
            warmth = 0.5f
        )
        // Security settings are left out on purpose.
        assertAllChanged(app, AppSettings(), except = setOf("appLock", "appLockDelay", "blockScreenshots"))
        assertAllChanged(reader, ReaderSettings(), except = emptySet())
        appPreferences.emit(app)
        readerPreferences.settings.value = reader
        repository.export("file:backup")
        appPreferences.emit(AppSettings())
        readerPreferences.settings.value = ReaderSettings()

        repository.import("file:backup")

        assertEquals(app, appPreferences.settings.first())
        // The brightness belongs to this device's screen.
        assertEquals(reader.copy(brightness = null), readerPreferences.settings.value)
    }

    @Test
    fun `the library's filters, grouping, order and layout come back into the stored preferences`() = runTest {
        val here = storedPreferences("here")
        here.setLibraryFilters(setOf(BookStatus.READING, BookStatus.FINISHED))
        here.setLibraryFavoritesOnly(true)
        here.setLibraryGroup(GroupLevel(GroupField.AUTHOR, "Jane Austen"))
        here.setLibrarySort(BookSort.TITLE)
        here.setLibrarySortDirection(SortDirection.DESCENDING)
        here.setLibraryLayout(LibraryLayout.DETAILS)
        val exported = here.settings.first()
        repositoryWith(here).export("file:backup")

        val there = storedPreferences("there")
        repositoryWith(there).import("file:backup")

        assertEquals(exported, there.settings.first())
    }

    private fun TestScope.storedPreferences(name: String) = DefaultAppPreferencesRepository(
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
            produceFile = { File(folder.root, "$name.preferences_pb") }
        )
    )

    private fun <T : Any> assertAllChanged(changed: T, defaults: T, except: Set<String>) {
        changed.javaClass.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) || it.name in except }
            .forEach {
                it.isAccessible = true
                assertNotEquals("${it.name} is still the default", it.get(defaults), it.get(changed))
            }
    }

    @Test
    fun `an import without settings takes the books and changes no preference`() = runTest {
        appPreferences.emit(AppSettings(themeMode = ThemeMode.DARK))
        readerPreferences.setTheme(ReaderTheme.SEPIA)
        backupPreferences.setFrequency(BackupFrequency.DAILY)
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        repository.export("file:backup")
        clearLibrary()
        appPreferences.emit(AppSettings())
        readerPreferences.settings.value = ReaderSettings()
        backupPreferences.setFrequency(BackupFrequency.WEEKLY)

        repository.import("file:backup", restoreSettings = false)

        assertEquals("Emma", books().single().title)
        assertEquals(AppSettings(), appPreferences.settings.first())
        assertEquals(ReaderSettings(), readerPreferences.settings.value)
        assertEquals(BackupFrequency.WEEKLY, backupPreferences.settings.value.frequency)
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun `automatic backup is restored, and turned on only with a folder this device can write to`() = runTest {
        appPreferences.emit(AppSettings())
        backupPreferences.setEnabled(true)
        backupPreferences.setFrequency(BackupFrequency.DAILY)
        backupPreferences.setBackupsKept(10)
        repository.export("file:backup")
        backupPreferences.settings.value = AutoBackupSettings()

        repository.import("file:backup")

        with(backupPreferences.settings.value) {
            assertFalse(isEnabled)
            assertEquals(BackupFrequency.DAILY, frequency)
            assertEquals(10, backupsKept)
        }
        assertEquals(listOf("cancel"), scheduler.calls)

        scheduler.calls.clear()
        documents.takeWritePermission("tree:backups")
        backupPreferences.setFolder("tree:backups")
        repository.import("file:backup")

        assertTrue(backupPreferences.settings.value.isEnabled)
        assertEquals(listOf("DAILY false"), scheduler.calls)
    }

    @Test
    fun `series and subjects come back, and an older file without them still imports`() = runTest {
        appPreferences.emit(AppSettings())
        metadata.add("picker:emma", title = "Emma", series = "The Saga", seriesIndex = 2.0, subjects = listOf("Gothic"))
        documents.file("picker:emma", 100)
        importer.import(documents.files.getValue("picker:emma"), folderId = null)
        repository.export("file:backup")
        clearLibrary()

        repository.import("file:backup")

        val restored = books().single()
        assertEquals("The Saga", restored.series)
        assertEquals(2.0, restored.seriesIndex)
        assertEquals(listOf("Gothic"), restored.subjects)

        clearLibrary()
        files.written["file:old"] = files.written.getValue("file:backup")
            .replace(Regex("\\s*\"(series|seriesIndex)\": [^,\\n]+,"), "")
            .replace(Regex("\\s*\"subjects\": \\[[^\\]]*\\],"), "")
        assertEquals(BackupOutcome.Imported(books = 1, bookmarks = 0), repository.import("file:old").counts())
        assertEquals(null, books().single().series)
    }

    @Test
    fun `a snapshot has the same hash whenever it is taken, and another once the library changes`() = runTest {
        appPreferences.emit(AppSettings())
        importer.import(epub("picker:emma", title = "Emma"), folderId = null)
        var time = 0L
        val stepping = object : Clock() {
            override fun now(): Long = ++time * 1000
        }
        val repository = DefaultBackupRepository(
            database,
            database.bookDao(),
            database.bookEditsDao(),
            database.bookmarkDao(),
            database.highlightDao(),
            appPreferences,
            readerPreferences,
            backupPreferences,
            scheduler,
            documents,
            files,
            stepping,
            lock,
            Dispatchers.Unconfined
        )

        val first = repository.snapshot()
        val second = repository.snapshot()

        assertFalse(first.isEmpty)
        // Only the time of the export differs.
        assertTrue(first.text != second.text)
        assertEquals(first.hash, second.hash)

        database.bookmarkDao().insert(bookmark(books().single().id))
        assertTrue(first.hash != repository.snapshot().hash)
    }

    @Test
    fun `a library without books is an empty snapshot`() = runTest {
        appPreferences.emit(AppSettings())

        assertTrue(repository.snapshot().isEmpty)
    }

    @Test
    fun `what the reader edited comes back beside what the book says, and edits made here are kept`() = runTest {
        appPreferences.emit(AppSettings())
        metadata.add("picker:emma", title = "Emma", isbn = "9780306406157", translator = "Ada Translator")
        documents.file("picker:emma", 100)
        importer.import(documents.files.getValue("picker:emma"), folderId = null)
        val id = books().single().id
        val edits = BookEditsEntity(
            bookId = id,
            title = "Emma, Revised",
            publisher = "",
            seriesIndex = CLEARED_SERIES_INDEX,
            subjects = listOf("Classic"),
            coverPath = "covers/chosen.jpg"
        )
        database.bookEditsDao().upsert(edits)
        repository.export("file:backup")
        assertTrue(files.written.getValue("file:backup").contains("\"isbn\": \"9780306406157\""))
        clearLibrary()

        repository.import("file:backup")

        val restored = books().single()
        assertEquals("Emma", restored.title)
        assertEquals("9780306406157", restored.isbn)
        assertEquals("Ada Translator", restored.translator)
        // The chosen picture is not in the backup.
        assertEquals(
            edits.copy(bookId = restored.id, coverPath = null),
            database.bookEditsDao().getByBookId(restored.id)
        )

        // Edited differently here since: importing again does not replace it.
        database.bookEditsDao().upsert(BookEditsEntity(bookId = restored.id, title = "Emma, Again"))
        repository.import("file:backup")
        assertEquals("Emma, Again", database.bookEditsDao().getByBookId(restored.id)?.title)
    }

    @Test
    fun `a backup without the newer details or edits still imports`() = runTest {
        appPreferences.emit(AppSettings())
        metadata.add("picker:emma", title = "Emma", isbn = "9780306406157")
        documents.file("picker:emma", 100)
        importer.import(documents.files.getValue("picker:emma"), folderId = null)
        repository.export("file:backup")
        clearLibrary()
        files.written["file:old"] = files.written.getValue("file:backup")
            .replace(Regex(",\\s*\"(subtitle|isbn|publishedAt|translator|editor|illustrator)\": [^,\\n]+"), "")

        assertEquals(BackupOutcome.Imported(books = 1, bookmarks = 0), repository.import("file:old").counts())

        assertNull(books().single().isbn)
        assertNull(database.bookEditsDao().getByBookId(books().single().id))
    }

    @Test
    fun `the sort direction comes back, and a file from before it leaves the field's usual one`() = runTest {
        appPreferences.emit(AppSettings(librarySort = BookSort.TITLE, librarySortDirection = SortDirection.DESCENDING))
        repository.export("file:backup")
        appPreferences.emit(AppSettings())

        repository.import("file:backup")

        assertEquals(BookSort.TITLE, appPreferences.settings.first().librarySort)
        assertEquals(SortDirection.DESCENDING, appPreferences.settings.first().librarySortDirection)

        files.written["file:old"] = files.written.getValue("file:backup")
            .replace(Regex("\\s*\"librarySortDirection\": \"[A-Z]+\","), "")
        appPreferences.emit(AppSettings())

        repository.import("file:old")

        assertEquals(SortDirection.ASCENDING, appPreferences.settings.first().librarySortDirection)
    }

    @Test
    fun `the history sort comes back, and a file from before it leaves the usual one`() = runTest {
        appPreferences.emit(
            AppSettings(historySort = HistorySort.PROGRESS, historySortDirection = SortDirection.ASCENDING)
        )
        repository.export("file:backup")
        appPreferences.emit(AppSettings())

        repository.import("file:backup")

        assertEquals(HistorySort.PROGRESS, appPreferences.settings.first().historySort)
        assertEquals(SortDirection.ASCENDING, appPreferences.settings.first().historySortDirection)

        files.written["file:old"] = files.written.getValue("file:backup")
            .replace(Regex("\\s*\"historySort(Direction)?\": \"[A-Z_]+\","), "")
        appPreferences.emit(AppSettings())

        repository.import("file:old")

        assertEquals(HistorySort.LAST_READ, appPreferences.settings.first().historySort)
        assertEquals(SortDirection.DESCENDING, appPreferences.settings.first().historySortDirection)
    }

    @Test
    fun `page numbers come back, and a file with the old names still sets them`() = runTest {
        appPreferences.emit(AppSettings())
        readerPreferences.setValue(ReaderValue.LINE_SPACING, 1.7f)
        readerPreferences.setValue(ReaderValue.VERTICAL_MARGIN, 32f)
        readerPreferences.setHyphenation(true)
        repository.export("file:backup")
        readerPreferences.resetToDefaults()

        repository.import("file:backup")

        assertEquals(
            ReaderSettings(lineSpacing = 1.7f, verticalMargin = 32f, hyphenation = true),
            readerPreferences.settings.value
        )

        files.written["file:old"] = """{"format":"spinebound-library","version":1,"exportedAt":1,"app":{},""" +
            """"reader":{"lineSpacing":"COMPACT","pageMargins":"RELAXED"},"books":[]}"""
        readerPreferences.resetToDefaults()

        repository.import("file:old")

        assertEquals(ReaderSettings(lineSpacing = 1.2f, sideMargin = 2f), readerPreferences.settings.value)
    }

    @Test
    fun `security settings are neither exported nor changed by an import`() = runTest {
        appPreferences.emit(AppSettings(appLock = true, blockScreenshots = true))
        repository.export("file:backup")
        val file = files.written.getValue("file:backup")
        assertFalse("appLock" in file || "blockScreenshots" in file)
        appPreferences.emit(AppSettings())

        repository.import("file:backup")

        assertEquals(AppSettings(), appPreferences.settings.first())
    }

    @Test
    fun `a file from before the covers progress switch leaves it as it is`() = runTest {
        appPreferences.emit(AppSettings())
        repository.export("file:backup")
        files.written["file:old"] = files.written.getValue("file:backup")
            .replace(Regex(",\\s*\"coversShowProgress\": (true|false)"), "")
        assertFalse("coversShowProgress" in files.written.getValue("file:old"))
        appPreferences.emit(AppSettings(showsCoverProgress = false))

        repository.import("file:old")

        assertFalse(appPreferences.settings.first().showsCoverProgress)
    }

    @Test
    fun `the continue reading shelf setting comes back, and a file from before it leaves it as it is`() = runTest {
        appPreferences.emit(AppSettings(continueReadingCarousel = true))
        repository.export("file:backup")
        appPreferences.emit(AppSettings())

        repository.import("file:backup")

        assertTrue(appPreferences.settings.first().continueReadingCarousel)

        files.written["file:old"] = files.written.getValue("file:backup")
            .replace(Regex("\\s*\"continueReadingCarousel\": (true|false),"), "")
        appPreferences.emit(AppSettings(continueReadingCarousel = true))

        repository.import("file:old")

        assertTrue(appPreferences.settings.first().continueReadingCarousel)
    }

    @Test
    fun `saved looks and custom colors come back, beside any looks already here`() = runTest {
        appPreferences.emit(AppSettings())
        val evening = SavedLook("Evening", BuiltInLook.SLATE.style)
        readerPreferences.setSavedLooks(listOf(evening))
        readerPreferences.setColors(0xFF112233.toInt(), 0xFFEEDDCC.toInt())
        readerPreferences.setTheme(ReaderTheme.NIGHT)
        repository.export("file:backup")

        val morning = SavedLook("Morning", BuiltInLook.PAPERBACK.style)
        readerPreferences.resetToDefaults()
        readerPreferences.setSavedLooks(listOf(morning))
        repository.import("file:backup")

        val settings = readerPreferences.settings.first()
        assertEquals(listOf(morning, evening), settings.savedLooks)
        assertEquals(ReaderTheme.NIGHT, settings.theme)
        assertEquals(0xFF112233.toInt(), settings.textColor)
        assertEquals(0xFFEEDDCC.toInt(), settings.pageColor)
    }

    @Test
    fun `the status bar and warmth come back, and the brightness stays the device's`() = runTest {
        appPreferences.emit(AppSettings())
        readerPreferences.setStatusBar(true)
        readerPreferences.setStatusItems(setOf(StatusItem.CLOCK))
        readerPreferences.setWarmth(0.4f)
        readerPreferences.setBrightness(0.2f)
        repository.export("file:backup")

        readerPreferences.resetToDefaults()
        readerPreferences.setBrightness(0.7f)
        repository.import("file:backup")

        val settings = readerPreferences.settings.first()
        assertTrue(settings.statusBar)
        assertEquals(setOf(StatusItem.CLOCK), settings.statusItems)
        assertEquals(0.4f, settings.warmth)
        assertEquals(0.7f, settings.brightness)
    }

    @Test
    fun `reader controls come back`() = runTest {
        val zones = TapZonePreset.ONE_HAND.zones
        appPreferences.emit(
            AppSettings(
                tapZones = zones,
                swipeUpAction = ReaderAction.BOOKMARK,
                volumeDownAction = ReaderAction.NEXT_PAGE,
                statusHoldActions = List(STATUS_HOLD_COUNT) { ReaderAction.SEARCH },
                autoScrollSpeed = 7,
                toolbarItems = listOf(ToolbarItem.ROTATE, ToolbarItem.CONTENTS),
                reversedContentsTabs = setOf(ContentsTab.HIGHLIGHTS)
            )
        )
        repository.export("file:backup")
        appPreferences.emit(AppSettings())

        repository.import("file:backup")

        val settings = appPreferences.settings.first()
        assertEquals(zones, settings.tapZones)
        assertEquals(ReaderAction.BOOKMARK, settings.swipeUpAction)
        assertEquals(ReaderAction.NEXT_PAGE, settings.volumeDownAction)
        assertEquals(ReaderAction.NOTHING, settings.volumeUpAction)
        assertEquals(List(STATUS_HOLD_COUNT) { ReaderAction.SEARCH }, settings.statusHoldActions)
        assertEquals(7, settings.autoScrollSpeed)
        assertEquals(listOf(ToolbarItem.ROTATE, ToolbarItem.CONTENTS), settings.toolbarItems)
        assertEquals(setOf(ContentsTab.HIGHLIGHTS), settings.reversedContentsTabs)
    }
}
