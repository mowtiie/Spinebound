package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.readium.PublicationProvider
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.TocEntry
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Layout
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.Url

sealed interface OpenResult {
    data class Opened(
        val sessionId: String,
        val title: String,
        val contents: List<TocEntry>,
        val position: Locator?,
        // The book's files in reading order.
        val readingOrder: List<Url> = emptyList(),
        // Pages drawn by the book itself, such as comics, which are never scrolled.
        val isFixedLayout: Boolean = false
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

    // Returns at once; the write outlives the caller.
    fun savePosition(bookId: Long, sessionId: String, position: Locator)

    fun markFinished(bookId: Long)

    fun close(sessionId: String)
}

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
        val book = bookDao.getById(bookId)?.takeUnless { it.isRemoved } ?: return OpenResult.Gone
        if (documentSource.info(book.uri) == null) {
            bookDao.setMissing(listOf(bookId), true)
            return OpenResult.Missing
        }
        val publication = publicationProvider.openEpub(book.uri) ?: return OpenResult.Unreadable
        try {
            // Computed here, off the main thread: the navigator would otherwise do it while being created.
            val contents = withContext(dispatcher) {
                publication.positions()
                publication.contents()
            }
            bookDao.setMissing(listOf(bookId), false)
            bookDao.markOpened(bookId, clock.now())
            val readingOrder = publication.readingOrder.map { it.url() }
            val sessionId = sessions.add(ReaderSession(publication, book.locator))
            val isFixedLayout = publication.metadata.layout == Layout.FIXED
            return OpenResult.Opened(sessionId, book.title, contents, book.locator, readingOrder, isFixedLayout)
        } catch (e: Throwable) {
            // Until the session owns it, leaving the reader while it opens must not leak the publication.
            publication.close()
            throw e
        }
    }

    override suspend fun locate(sessionId: String, progression: Float): Locator? =
        sessions.get(sessionId)?.publication?.locateProgression(progression.toDouble())

    override fun savePosition(bookId: Long, sessionId: String, position: Locator) {
        sessions.get(sessionId)?.position = position
        val progression = position.locations.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f
        scope.launch { bookDao.updatePosition(bookId, position, progression, clock.now()) }
    }

    override fun markFinished(bookId: Long) {
        scope.launch { bookDao.setFinished(listOf(bookId), true) }
    }

    override fun close(sessionId: String) = sessions.close(sessionId)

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
