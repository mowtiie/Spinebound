package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.core.Traces
import com.mowtiie.spinebound.core.traced
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.readium.BookFacts
import com.mowtiie.spinebound.data.readium.PublicationProvider
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.SearchHit
import com.mowtiie.spinebound.domain.model.TocEntry
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Layout
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.search.isSearchable
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.data.Container
import org.readium.r2.shared.util.resource.Resource

sealed interface OpenResult {
    data class Opened(
        val sessionId: String,
        val title: String,
        val contents: List<TocEntry>,
        val position: Locator?,
        // The book's files in reading order.
        val readingOrder: List<Url> = emptyList(),
        // Pages drawn by the book itself, such as comics, which are never scrolled.
        val isFixedLayout: Boolean = false,
        // False for books without searchable text.
        val isSearchable: Boolean = false,
        // A reflowable book with a file so large that laying it out in pages takes minutes.
        val hasVeryLongChapter: Boolean = false
    ) : OpenResult

    data object Missing : OpenResult

    data object Unreadable : OpenResult

    // The book is no longer in the library.
    data object Gone : OpenResult
}

interface ReadingRepository {
    suspend fun open(bookId: Long): OpenResult

    // The position at a point 0..1 of the whole book.
    suspend fun locate(sessionId: String, progression: Float): Locator?

    // Matches arrive a file at a time, in reading order. The flow fails if the book cannot be read.
    fun search(sessionId: String, query: String): Flow<List<SearchHit>>

    // Returns at once; the write outlives the caller.
    fun savePosition(bookId: Long, sessionId: String, position: Locator)

    fun markFinished(bookId: Long)

    fun close(sessionId: String)
}

// Pages of one file this size take about seven seconds to lay out, and several times that for larger ones.
const val VERY_LONG_CHAPTER_BYTES = 1_000_000L

// Short enough on the left that the match is not pushed out of a three line snippet.
private const val CONTEXT_BEFORE = 40
private const val CONTEXT_AFTER = 100
private val WHITESPACE = Regex("\\s+")

@OptIn(ExperimentalReadiumApi::class)
class DefaultReadingRepository @Inject constructor(
    private val bookDao: BookDao,
    private val documentSource: DocumentSource,
    private val publicationProvider: PublicationProvider,
    private val sessions: ReaderSessionStore,
    private val clock: Clock,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    // The last save happens as the reader is being left.
    @param:ApplicationScope private val scope: CoroutineScope
) : ReadingRepository {
    override suspend fun open(bookId: Long): OpenResult {
        val book = traced(Traces.LOOKUP) { bookDao.getById(bookId) }?.takeUnless { it.isRemoved }
            ?: return OpenResult.Gone
        val file = traced(Traces.FILE_CHECK) { documentSource.info(book.uri) }
        if (file == null) {
            bookDao.setMissing(listOf(bookId), true)
            return OpenResult.Missing
        }
        // Left a moment ago and the file is as it was: nothing needs to be read again.
        val key = bookId to file
        sessions.take(key)?.let { kept -> return reopened(bookId, book.title, book.locator, kept) }
        sessions.releaseKept()
        val epub = traced(Traces.PARSE) { publicationProvider.openForReading(book.uri) }
            ?: return OpenResult.Unreadable
        val publication = epub.publication
        try {
            // Computed here, off the main thread: the navigator would otherwise do it while being created.
            // Counted while the contents are read: in a long book each takes a while.
            val contents = withContext(dispatcher) {
                val positions = async { traced(Traces.POSITIONS) { publication.positions() } }
                val contents = traced(Traces.CONTENTS) { publication.contents() }
                positions.await()
                contents
            }
            traced(Traces.WRITES) {
                bookDao.setMissing(listOf(bookId), false)
                bookDao.markOpened(bookId, clock.now())
            }
            val readingOrder = publication.readingOrder.map { it.url() }
            val isFixedLayout = publication.metadata.layout == Layout.FIXED
            val isSearchable = publication.isSearchable && !isFixedLayout
            // Before the session exists: this can be cancelled or fail, and nothing would close the session.
            val hasVeryLongChapter = !isFixedLayout &&
                traced(Traces.LONG_CHAPTER) { withContext(dispatcher) { publication.hasVeryLongChapter(epub.files) } }
            val facts = BookFacts(contents, readingOrder, isFixedLayout, isSearchable, hasVeryLongChapter)
            val sessionId = sessions.add(ReaderSession(publication, book.locator, key, facts))
            return opened(sessionId, book.title, book.locator, facts)
        } catch (e: Throwable) {
            // Until the session owns it, leaving the reader while it opens must not leak the publication.
            publication.close()
            throw e
        }
    }

    private suspend fun reopened(bookId: Long, title: String, position: Locator?, kept: ReaderSession): OpenResult {
        val facts = checkNotNull(kept.facts)
        traced(Traces.WRITES) {
            bookDao.setMissing(listOf(bookId), false)
            bookDao.markOpened(bookId, clock.now())
        }
        val sessionId = sessions.add(ReaderSession(kept.publication, position, kept.key, facts))
        return opened(sessionId, title, position, facts)
    }

    private fun opened(sessionId: String, title: String, position: Locator?, facts: BookFacts) = OpenResult.Opened(
        sessionId,
        title,
        facts.contents,
        position,
        facts.readingOrder,
        facts.isFixedLayout,
        facts.isSearchable,
        facts.hasVeryLongChapter
    )

    override suspend fun locate(sessionId: String, progression: Float): Locator? =
        sessions.get(sessionId)?.publication?.locateProgression(progression.toDouble())

    override fun search(sessionId: String, query: String): Flow<List<SearchHit>> = flow {
        val iterator = sessions.get(sessionId)?.publication?.search(query) ?: return@flow
        try {
            // A file that cannot be read is passed over: the iterator has already moved on to the next one.
            // It is only a failure if that leaves nothing to show.
            var failure: String? = null
            var hasMatches = false
            var isAtEnd = false
            while (!isAtEnd) {
                iterator.next().fold(
                    onSuccess = { batch ->
                        if (batch == null) {
                            isAtEnd = true
                        } else {
                            hasMatches = true
                            emit(batch.locators.map { it.toSearchHit() })
                        }
                    },
                    onFailure = { failure = it.message }
                )
            }
            failure?.takeUnless { hasMatches }?.let { throw IOException(it) }
        } finally {
            iterator.close()
        }
    }.flowOn(dispatcher)

    private fun Locator.toSearchHit() = SearchHit(
        locator = this,
        before = text.before.orEmpty().onOneLine().lastWords(CONTEXT_BEFORE),
        match = text.highlight.orEmpty().onOneLine(),
        after = text.after.orEmpty().onOneLine().firstWords(CONTEXT_AFTER)
    )

    // Cut to length without leaving part of a word, except where one word is longer than the room.
    private fun String.lastWords(length: Int): String {
        if (this.length <= length) return this
        val end = takeLast(length)
        return if (this[this.length - length - 1] == ' ') end else end.substringAfter(' ')
    }

    private fun String.firstWords(length: Int): String {
        if (this.length <= length) return this
        val start = take(length)
        return if (this[length] == ' ') start else start.substringBeforeLast(' ')
    }

    private fun String.onOneLine() = replace(WHITESPACE, " ")

    override fun savePosition(bookId: Long, sessionId: String, position: Locator) {
        sessions.get(sessionId)?.position = position
        val progression = position.locations.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f
        scope.launch { bookDao.updatePosition(bookId, position, progression, clock.now()) }
    }

    override fun markFinished(bookId: Long) {
        scope.launch { bookDao.setFinished(listOf(bookId), true) }
    }

    override fun close(sessionId: String) = sessions.close(sessionId)

    // The size comes from the archive's index, so the file is not read. It is asked of the files as stored: a page
    // that is changed as it is read only knows its size once all of it has been read and changed.
    private suspend fun Publication.hasVeryLongChapter(files: Container<Resource>): Boolean = readingOrder.any { link ->
        if (link.mediaType?.isHtml != true) return@any false
        val resource = files[link.url()] ?: return@any false
        try {
            (resource.length().getOrNull() ?: 0L) > VERY_LONG_CHAPTER_BYTES
        } finally {
            resource.close()
        }
    }

    private fun Publication.contents(): List<TocEntry> {
        fun flatten(links: List<Link>, depth: Int): List<TocEntry> = links.flatMap { link ->
            val title = link.title?.trim()
            val locator = locatorFromLink(link)
            val entry = if (title.isNullOrEmpty() || locator == null) null else TocEntry(title, depth, locator)
            listOfNotNull(entry) + flatten(link.children, depth + 1)
        }
        return flatten(tableOfContents, 0)
    }
}
