package com.mowtiie.spinebound.data.importer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.domain.model.ImportProgress
import com.mowtiie.spinebound.domain.model.ImportSummary
import com.mowtiie.spinebound.fake.FakeImportKeepAlive
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScanRunnerTest : ImporterTest() {
    @get:Rule
    val folder = TemporaryFolder()

    private val tracker = ImportTracker()
    private val keepAlive = FakeImportKeepAlive()

    private fun runner(reader: PublicationMetadataReader = metadata): ScanRunner {
        val scanning =
            BookImporter(database.bookDao(), database.watchedFolderDao(), documents, reader, covers, Clock(), lock)
        val scanner = FolderScanner(
            database.watchedFolderDao(),
            database.bookDao(),
            documents,
            scanning,
            Clock(),
            lock
        )
        val refresher = MetadataRefresher(
            database.bookDao(),
            database.bookEditsDao(),
            reader,
            covers,
            PreferenceDataStoreFactory.create(produceFile = { File(folder.root, "scan.preferences_pb") }),
            lock,
            tracker
        )
        return ScanRunner(scanner, refresher, tracker, keepAlive, CoroutineScope(Dispatchers.Default))
    }

    private suspend fun watch(name: String, vararg books: String) {
        database.watchedFolderDao().insert(WatchedFolderEntity(treeUri = "tree:$name", displayName = name))
        documents.folders["tree:$name"] = books.map { epub(it, title = it) }
    }

    @Test
    fun `a scan adds a new folder's books and reports them`() = runTest {
        watch("books", "tree:a", "tree:b")

        runner().scanAndAwait()

        assertEquals(2, books().size)
        assertEquals(ImportSummary(added = 2), tracker.state.value.summary)
        assertEquals(null, tracker.state.value.progress)
        assertEquals(1, keepAlive.starts)
        tracker.awaitIdle()
    }

    @Test
    fun `scans run one at a time, with at most one more waiting`() = runTest {
        watch("books", "tree:a")
        val gate = CompletableDeferred<Unit>()
        val reading = CompletableDeferred<Unit>()
        val runner = runner(
            object : PublicationMetadataReader by metadata {
                override suspend fun read(uri: String): PublicationMetadata? {
                    reading.complete(Unit)
                    gate.await()
                    return metadata.read(uri)
                }
            }
        )
        runner.schedule(afterRunning = false)
        reading.await()

        // Neither of these starts anything while the first runs, and the second joins the one already waiting.
        runner.schedule(afterRunning = false)
        runner.schedule(afterRunning = true)
        runner.schedule(afterRunning = true)
        assertEquals(1, tracker.runningImports.value)
        gate.complete(Unit)
        tracker.awaitIdle()

        assertEquals(1, books().size)
        assertEquals(1, keepAlive.starts)
    }

    @Test
    fun `resuming scans only if the app has not yet`() = runTest {
        val runner = runner()
        runner.scanAndAwait()

        runner.resume()

        assertEquals(1, keepAlive.starts)
    }

    @Test
    fun `a scan that fails clears its progress and leaves the next one to try`() = runTest {
        watch("books", "tree:a")
        var fails = true
        val runner = runner(
            object : PublicationMetadataReader by metadata {
                override suspend fun read(uri: String): PublicationMetadata? {
                    check(!fails)
                    return metadata.read(uri)
                }
            }
        )

        runner.scanAndAwait()
        assertEquals(null, tracker.state.value.progress)
        tracker.awaitIdle()
        fails = false
        runner.scanAndAwait()

        assertEquals(1, books().size)
    }

    @Test
    fun `a scan finishing what was begun says so at once`() = runTest {
        val shown = mutableListOf<ImportProgress?>()
        val runner = runner(
            object : PublicationMetadataReader by metadata {
                override suspend fun read(uri: String): PublicationMetadata? {
                    shown += tracker.state.value.progress
                    return metadata.read(uri)
                }
            }
        )
        // The details of an empty library are up to date after this, as on any start but the first.
        runner.scanAndAwait()
        database.bookDao().insert(
            BookEntity(
                uri = "picker:a",
                title = "Book",
                author = null,
                coverPath = COVER_PENDING,
                fileSize = 100,
                addedAt = 1
            )
        )
        documents.file("picker:a")
        metadata.add("picker:a", cover = byteArrayOf(1))

        runner.scanAndAwait()

        assertEquals(listOf(ImportProgress(0, 1)), shown)
    }
}
