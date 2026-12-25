package com.mowtiie.spinebound.data.importer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.domain.model.ImportProgress
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class MetadataRefresherTest : ImporterTest() {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val tracker = ImportTracker()

    private fun TestScope.refresher(reader: PublicationMetadataReader = metadata) = MetadataRefresher(
        database.bookDao(),
        database.bookEditsDao(),
        reader,
        covers,
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
            produceFile = { File(temporaryFolder.root, "refresh.preferences_pb") }
        ),
        lock,
        tracker
    )

    @Test
    fun `updates authors and adds missing covers once, keeping covers that worked`() = runTest {
        val bare = database.bookDao().insert(book(uri = "picker:a").copy(author = "Everyone"))
        val covered = database.bookDao().insert(book(uri = "picker:b").copy(coverPath = "covers/old.jpg"))
        metadata.add("picker:a", author = "Kenichi", cover = byteArrayOf(1))
        metadata.add("picker:b", author = "Tadashi Kubou", cover = byteArrayOf(2))
        val refresher = refresher()

        refresher.refreshOutdated()

        assertEquals("Kenichi", database.bookDao().getById(bare)?.author)
        assertEquals("covers/0.jpg", database.bookDao().getById(bare)?.coverPath)
        assertEquals("covers/old.jpg", database.bookDao().getById(covered)?.coverPath)

        metadata.add("picker:a", author = "Changed")
        refresher.refreshOutdated()
        assertEquals("Kenichi", database.bookDao().getById(bare)?.author)
    }

    @Test
    fun `reads the series and subjects of books already in the library`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:a"))
        metadata.add("picker:a", series = "The Saga", seriesIndex = 2.0, subjects = listOf("Gothic", "Horror"))

        refresher().refreshOutdated()

        val updated = checkNotNull(database.bookDao().getById(id))
        assertEquals("The Saga", updated.series)
        assertEquals(2.0, updated.seriesIndex)
        assertEquals(listOf("Gothic", "Horror"), updated.subjects)
    }

    @Test
    fun `leaves removed, missing and unreadable books alone`() = runTest {
        val removed = database.bookDao().insert(book(uri = "picker:removed").copy(isRemoved = true))
        val missing = database.bookDao().insert(book(uri = "picker:missing").copy(isMissing = true))
        val broken = database.bookDao().insert(book(uri = "picker:broken"))
        metadata.add("picker:removed", author = "New")
        metadata.add("picker:missing", author = "New")

        refresher().refreshOutdated()

        listOf(removed, missing, broken).forEach { assertNull(database.bookDao().getById(it)?.author) }
    }

    @Test
    fun `reads a lost cover again once its book can be opened`() = runTest {
        val lost = database.bookDao().insert(book(uri = "picker:lost").copy(coverPath = "covers/gone.jpg"))
        val kept = database.bookDao().insert(book(uri = "picker:kept").copy(coverPath = "covers/here.jpg"))
        val missing = database.bookDao().insert(
            book(uri = "picker:missing").copy(coverPath = "covers/later.jpg", isMissing = true)
        )
        covers.lost += listOf("covers/gone.jpg", "covers/later.jpg")
        listOf("picker:lost", "picker:kept", "picker:missing").forEach { metadata.add(it, cover = byteArrayOf(1)) }

        refresher().restoreCovers()

        assertEquals("covers/0.jpg", database.bookDao().getById(lost)?.coverPath)
        assertEquals("covers/here.jpg", database.bookDao().getById(kept)?.coverPath)
        assertEquals("covers/later.jpg", database.bookDao().getById(missing)?.coverPath)
    }

    @Test
    fun `keeps a lost cover to try again when it cannot be rebuilt`() = runTest {
        val full = database.bookDao().insert(book(uri = "picker:full").copy(coverPath = "covers/full.jpg"))
        val bare = database.bookDao().insert(book(uri = "picker:bare").copy(coverPath = "covers/bare.jpg"))
        covers.lost += listOf("covers/full.jpg", "covers/bare.jpg")
        covers.isFull = true
        metadata.add("picker:full", cover = byteArrayOf(1))
        metadata.add("picker:bare")

        refresher().restoreCovers()

        assertEquals("covers/full.jpg", database.bookDao().getById(full)?.coverPath)
        // With no cover in the book there is nothing to wait for.
        assertNull(database.bookDao().getById(bare)?.coverPath)
    }

    @Test
    fun `reads the covers of imported books once their files are there, and a book without one only once`() = runTest {
        val covered = database.bookDao().insert(book(uri = "picker:a").copy(coverPath = COVER_PENDING))
        val bare = database.bookDao().insert(book(uri = "picker:b").copy(coverPath = COVER_PENDING))
        val missing = database.bookDao().insert(
            book(uri = "picker:c").copy(coverPath = COVER_PENDING, isMissing = true)
        )
        metadata.add("picker:a", cover = byteArrayOf(1))
        metadata.add("picker:b")
        val refresher = refresher()
        val steps = mutableListOf<ImportProgress?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            tracker.state.collect { steps += it.progress }
        }

        refresher.restoreCovers()

        assertEquals("covers/0.jpg", database.bookDao().getById(covered)?.coverPath)
        assertNull(database.bookDao().getById(bare)?.coverPath)
        assertEquals(COVER_PENDING, database.bookDao().getById(missing)?.coverPath)
        assertEquals(
            listOf(null, ImportProgress(0, 2), ImportProgress(1, 2), ImportProgress(2, 2), null),
            steps
        )

        steps.clear()
        refresher.restoreCovers()
        assertTrue(steps.isEmpty())
    }

    @Test
    fun `reads covers four at once, and two runs together read each book once`() = runTest {
        var reading = 0
        var mostAtOnce = 0
        val reads = mutableListOf<String>()
        val slow = object : PublicationMetadataReader by metadata {
            override suspend fun read(uri: String): PublicationMetadata? {
                mostAtOnce = maxOf(mostAtOnce, ++reading)
                reads += uri
                delay(100)
                reading--
                return metadata.read(uri)
            }
        }
        val uris = (1..20).map { "picker:$it" }
        uris.forEach {
            database.bookDao().insert(book(uri = it).copy(coverPath = COVER_PENDING))
            metadata.add(it, cover = byteArrayOf(1))
        }
        val refresher = refresher(slow)

        listOf(async { refresher.restoreCovers() }, async { refresher.restoreCovers() }).awaitAll()

        assertEquals(4, mostAtOnce)
        assertEquals(uris.sorted(), reads.sorted())
        assertTrue(books().none { it.coverPath == COVER_PENDING })
    }

    @Test
    fun `a cover that cannot be read is tried again without showing progress`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:broken").copy(coverPath = COVER_PENDING))
        val refresher = refresher()
        refresher.restoreCovers()
        val shown = mutableListOf<ImportProgress?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            tracker.state.collect { shown += it.progress }
        }

        refresher.restoreCovers()
        assertEquals(listOf(null), shown)

        metadata.add("picker:broken", cover = byteArrayOf(1))
        refresher.restoreCovers()
        assertEquals("covers/0.jpg", database.bookDao().getById(id)?.coverPath)
    }

    @Test
    fun `repairs a library imported before covers were marked`() = runTest {
        val found = database.bookDao().insert(book(uri = "picker:found"))
        val missing = database.bookDao().insert(book(uri = "picker:missing").copy(isMissing = true))
        val kept = database.bookDao().insert(
            book(uri = "picker:kept").copy(isMissing = true, coverPath = "covers/kept.jpg")
        )
        metadata.add("picker:found", cover = byteArrayOf(1))

        refresher().refreshOutdated()

        assertEquals("covers/0.jpg", database.bookDao().getById(found)?.coverPath)
        assertEquals(COVER_PENDING, database.bookDao().getById(missing)?.coverPath)
        assertEquals("covers/kept.jpg", database.bookDao().getById(kept)?.coverPath)
    }

    @Test
    fun `reads the subtitle, ISBN, date and translator of books already in the library`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:a"))
        metadata.add(
            "picker:a",
            subtitle = "A Study",
            isbn = "9780306406157",
            publishedAt = 1_000L,
            translator = "Ada Translator"
        )

        refresher().refreshOutdated()

        val updated = checkNotNull(database.bookDao().getById(id))
        assertEquals("A Study", updated.subtitle)
        assertEquals("9780306406157", updated.isbn)
        assertEquals(1_000L, updated.publishedAt)
        assertEquals("Ada Translator", updated.translator)
    }

    @Test
    fun `a refresh leaves what the reader edited alone`() = runTest {
        val id = database.bookDao().insert(book(uri = "picker:a").copy(author = "Everyone"))
        val edits = BookEditsEntity(bookId = id, author = "Mary Ann Evans", coverPath = "covers/chosen.jpg")
        database.bookEditsDao().upsert(edits)
        metadata.add("picker:a", author = "Kenichi", cover = byteArrayOf(1))

        refresher().refreshOutdated()

        assertEquals("Kenichi", database.bookDao().getById(id)?.author)
        assertEquals(edits, database.bookEditsDao().getByBookId(id))
    }

    @Test
    fun `a chosen cover that is gone after a restore is dropped, and with nothing else edited so are the edits`() =
        runTest {
            val lost = database.bookDao().insert(book(uri = "picker:lost"))
            val lostAndEdited = database.bookDao().insert(book(uri = "picker:edited"))
            val kept = database.bookDao().insert(book(uri = "picker:kept"))
            database.bookEditsDao().upsert(BookEditsEntity(bookId = lost, coverPath = "covers/gone.jpg"))
            database.bookEditsDao().upsert(
                BookEditsEntity(bookId = lostAndEdited, title = "Changed", coverPath = "covers/gone-too.jpg")
            )
            database.bookEditsDao().upsert(BookEditsEntity(bookId = kept, coverPath = "covers/here.jpg"))
            covers.lost += listOf("covers/gone.jpg", "covers/gone-too.jpg")

            refresher().restoreCovers()

            assertNull(database.bookEditsDao().getByBookId(lost))
            assertEquals(
                BookEditsEntity(bookId = lostAndEdited, title = "Changed"),
                database.bookEditsDao().getByBookId(lostAndEdited)
            )
            assertEquals("covers/here.jpg", database.bookEditsDao().getByBookId(kept)?.coverPath)
        }
}
