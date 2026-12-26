package com.mowtiie.spinebound.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.data.importer.BookImporter
import com.mowtiie.spinebound.data.importer.COVER_PENDING
import com.mowtiie.spinebound.data.importer.ImportTracker
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.MetadataRefresher
import com.mowtiie.spinebound.data.importer.PendingImports
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.ScanScheduler
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.fake.FakeCoverStore
import com.mowtiie.spinebound.fake.FakeDocumentSource
import com.mowtiie.spinebound.fake.FakeImportKeepAlive
import com.mowtiie.spinebound.fake.FakeMetadataReader
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ImportRepositoryTest : DatabaseTest() {
    private val documents = FakeDocumentSource()
    private val metadata = FakeMetadataReader()
    private val tracker = ImportTracker()
    private val covers = FakeCoverStore()

    @get:Rule
    val temporaryFolder = TemporaryFolder()
    private val scheduled = MutableStateFlow(emptyList<Boolean>())
    private val resumedScans = MutableStateFlow(0)
    private val keepAlive = FakeImportKeepAlive()
    private val pending by lazy {
        PendingImports(
            PreferenceDataStoreFactory.create(
                produceFile = { File(temporaryFolder.root, "pending.preferences_pb") }
            )
        )
    }

    private val repository by lazy {
        val importer =
            BookImporter(
                database.bookDao(),
                database.watchedFolderDao(),
                documents,
                metadata,
                covers,
                Clock(),
                LibraryLock()
            )
        DefaultImportRepository(
            importer,
            database.bookDao(),
            documents,
            DefaultFolderRepository(
                database.watchedFolderDao(),
                database.bookDao(),
                documents,
                LibraryLock(),
                Dispatchers.Unconfined
            ),
            tracker,
            MetadataRefresher(
                database.bookDao(),
                database.bookEditsDao(),
                metadata,
                covers,
                PreferenceDataStoreFactory.create(
                    produceFile = { File(temporaryFolder.root, "import.preferences_pb") }
                ),
                LibraryLock(),
                tracker
            ),
            object : ScanScheduler {
                override fun resume() {
                    resumedScans.update { it + 1 }
                }

                override fun schedule(afterRunning: Boolean) {
                    scheduled.update { it + afterRunning }
                }

                override suspend fun scanAndAwait() = Unit
            },
            pending,
            keepAlive,
            CoroutineScope(Dispatchers.Unconfined)
        )
    }

    // The import finishes on Room's threads, so wait for the summary to appear.
    private suspend fun summary(): ImportSummary? = tracker.state.first { it.summary != null }.summary

    @Test
    fun `picking the files of imported books reads their covers and counts them as found`() = runTest {
        database.bookDao().insert(book(uri = "picker:a").copy(isMissing = true, coverPath = COVER_PENDING))
        documents.file("picker:a")
        metadata.add("picker:a", cover = byteArrayOf(1))

        repository.importFiles(listOf("picker:a"))

        assertEquals(ImportSummary(found = 1), summary())
        assertEquals("covers/0.jpg", database.bookDao().getAll().single().coverPath)
    }

    @Test
    fun `books a rescan found while their files were being picked still count as found`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:a").copy(isMissing = true))
        documents.file("picker:a")
        documents.onTakePermission = { runBlocking { database.bookDao().setMissing(listOf(id), false) } }

        repository.importFiles(listOf("picker:a"))

        assertEquals(ImportSummary(found = 1), summary())
    }

    @Test
    fun `releases the permission of broken files and keeps it for added books`() = runTest {
        documents.file("picker:good")
        metadata.add("picker:good")
        documents.file("picker:broken", size = 5)

        repository.importFiles(listOf("picker:good", "picker:broken"))

        assertEquals(ImportSummary(added = 1, failed = 1), summary())
        assertEquals(listOf("picker:broken"), documents.released)
    }

    @Test
    fun `picking a book again does not release the permission it is read through`() = runTest {
        database.bookDao().insert(book(uri = "picker:a"))
        documents.file("picker:a")

        repository.importFiles(listOf("picker:a"))

        assertEquals(ImportSummary(skipped = 1), summary())
        assertEquals(emptyList<String>(), documents.released)
    }

    @Test
    fun `picked files beyond one group are all added`() = runTest {
        val uris = (1..30).map { "picker:$it" }
        uris.forEach {
            documents.file(it)
            metadata.add(it, title = "Book $it")
        }

        repository.importFiles(uris)

        assertEquals(ImportSummary(added = 30), summary())
        assertEquals(emptyList<String>(), documents.released)
    }

    @Test
    fun `stops at the permission limit`() = runTest {
        documents.permissionResult = PermissionResult.LIMIT_REACHED

        repository.importFiles(listOf("picker:a"))

        assertEquals(ImportSummary(limitReached = true), summary())
        assertEquals(0, database.bookDao().getAll().size)
    }

    @Test
    fun `files are kept until they are added, and finished when the app is next started`() = runTest {
        documents.file("picker:a")
        metadata.add("picker:a")
        // As left by a process that ended before adding it.
        pending.add(listOf("picker:a"))
        documents.held += "picker:a"

        repository.resume()

        assertEquals(ImportSummary(added = 1), summary())
        tracker.awaitIdle()
        assertEquals(emptyList<String>(), pending.read())
        assertEquals(1, keepAlive.starts)
        assertEquals(1, resumedScans.value)
    }

    @Test
    fun `a file added just before the process ended is not counted again`() = runTest {
        database.bookDao().insert(book(uri = "picker:a"))
        pending.add(listOf("picker:a"))

        repository.resume()

        assertEquals(emptyList<String>(), pending.read())
        assertEquals(null, tracker.state.value.summary)
        assertEquals(0, keepAlive.starts)
    }

    @Test
    fun `a waiting file without permission is dropped quietly`() = runTest {
        pending.add(listOf("picker:restored"))

        repository.resume()

        assertEquals(emptyList<String>(), pending.read())
        assertEquals(null, tracker.state.value.summary)
    }

    @Test
    fun `files that keep taking the app down are given up on`() = runTest {
        pending.add(listOf("picker:a"))
        documents.held += "picker:a"
        repeat(3) { pending.countAttempt() }

        repository.resume()

        assertEquals(emptyList<String>(), pending.read())
        assertEquals(emptySet<String>(), documents.held)
        assertEquals(ImportSummary(failed = 1), tracker.state.value.summary)
    }

    @Test
    fun `an import that fails lets go of what it held and says so`() = runTest {
        documents.file("picker:a")
        var calls = 0
        documents.onTakePermission = { check(calls++ == 0) }

        repository.importFiles(listOf("picker:a"))

        assertEquals(ImportSummary(failed = 1), summary())
        tracker.awaitIdle()
        assertEquals(emptyList<String>(), pending.read())
        assertEquals(emptySet<String>(), documents.held)
        assertEquals(null, tracker.state.value.progress)
    }

    @Test
    fun `picked files are not kept once they are done with`() = runTest {
        documents.file("picker:a")
        metadata.add("picker:a")

        repository.importFiles(listOf("picker:a"))
        summary()
        tracker.awaitIdle()

        assertEquals(emptyList<String>(), pending.read())
    }

    @Test
    fun `adding a folder schedules a scan after any running one`() = runTest {
        repository.addFolder("tree:books")
        // The folder is added on Room's threads, and the scan is asked for only after that.
        scheduled.first { it.isNotEmpty() }
        repository.rescan()

        assertEquals(listOf(true, false), scheduled.value)
    }
}
