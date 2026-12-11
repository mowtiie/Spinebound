package com.mowtiie.spinebound.data.backup

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.importer.ImportOutcome
import com.mowtiie.spinebound.data.importer.ImporterTest
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.fake.FakeAppPreferencesRepository
import com.mowtiie.spinebound.fake.FakeReaderPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BackupRepositoryTest : ImporterTest() {
    private class FakeBackupFiles : BackupFiles {
        val written = mutableMapOf<String, String>()

        override suspend fun write(uri: String, text: String): Boolean {
            if (uri.startsWith("readonly:")) return false
            written[uri] = text
            return true
        }

        override suspend fun read(uri: String): String? = written[uri]
    }

    private val files = FakeBackupFiles()
    private val appPreferences = FakeAppPreferencesRepository()
    private val readerPreferences = FakeReaderPreferencesRepository()
    private lateinit var repository: BackupRepository

    @Before
    fun createRepository() {
        repository = DefaultBackupRepository(
            database.bookDao(),
            database.bookmarkDao(),
            appPreferences,
            readerPreferences,
            documents,
            files,
            Clock(),
            lock
        )
    }

    private suspend fun bookmarks() = database.bookmarkDao().getAll()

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

        assertEquals(BackupOutcome.Imported(books = 1, bookmarks = 1), repository.import("file:backup"))

        val restored = books().single()
        assertEquals("Emma", restored.title)
        assertTrue(restored.isMissing)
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

        assertEquals(BackupOutcome.Imported(books = 1, bookmarks = 0), outcome)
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
}
