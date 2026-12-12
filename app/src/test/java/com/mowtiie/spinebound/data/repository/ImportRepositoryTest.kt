package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.DatabaseTest
import com.mowtiie.spinebound.data.importer.BookImporter
import com.mowtiie.spinebound.data.importer.ImportTracker
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.importer.PermissionResult
import com.mowtiie.spinebound.data.importer.ScanScheduler
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.fake.FakeCoverStore
import com.mowtiie.spinebound.fake.FakeDocumentSource
import com.mowtiie.spinebound.fake.FakeMetadataReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportRepositoryTest : DatabaseTest() {
    private val documents = FakeDocumentSource()
    private val metadata = FakeMetadataReader()
    private val tracker = ImportTracker()
    private val scheduled = MutableStateFlow(emptyList<Boolean>())

    private val repository by lazy {
        val importer =
            BookImporter(
                database.bookDao(),
                database.watchedFolderDao(),
                documents,
                metadata,
                FakeCoverStore(),
                Clock(),
                LibraryLock()
            )
        DefaultImportRepository(
            importer,
            documents,
            DefaultFolderRepository(
                database.watchedFolderDao(),
                database.bookDao(),
                documents,
                LibraryLock(),
                Dispatchers.Unconfined
            ),
            tracker,
            object : ScanScheduler {
                override fun schedule(afterRunning: Boolean) {
                    scheduled.update { it + afterRunning }
                }

                override suspend fun scanAndAwait() = Unit
            },
            CoroutineScope(Dispatchers.Unconfined)
        )
    }

    // The import finishes on Room's threads, so wait for the summary to appear.
    private suspend fun summary(): ImportSummary? = tracker.state.first { it.summary != null }.summary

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
    fun `adding a folder schedules a scan after any running one`() = runTest {
        repository.addFolder("tree:books")
        // The folder is added on Room's threads, and the scan is asked for only after that.
        scheduled.first { it.isNotEmpty() }
        repository.rescan()

        assertEquals(listOf(true, false), scheduled.value)
    }
}
