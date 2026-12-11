package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.Converters
import com.mowtiie.spinebound.data.db.dao.BookmarkDao
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.READING_ORDER
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.readium.r2.shared.publication.Locator

interface BookmarkRepository {
    // In reading order.
    fun observe(bookId: Long): Flow<List<Bookmark>>

    // Every book's, in no set order.
    fun observeAll(): Flow<List<Bookmark>>

    suspend fun add(bookId: Long, locator: Locator, chapterTitle: String?, snippet: String?, note: String? = null)

    suspend fun delete(bookmarks: List<Bookmark>)

    // Puts deleted bookmarks back as they were.
    suspend fun restore(bookmarks: List<Bookmark>)
}

class DefaultBookmarkRepository @Inject constructor(private val bookmarkDao: BookmarkDao, private val clock: Clock) :
    BookmarkRepository {
    private val converters = Converters()

    override fun observe(bookId: Long): Flow<List<Bookmark>> =
        // A bookmark whose position cannot be read cannot be gone to, so it is left out.
        bookmarkDao.observeForBook(bookId).map { entities ->
            entities.mapNotNull { it.toBookmark() }.sortedWith(READING_ORDER)
        }

    override fun observeAll(): Flow<List<Bookmark>> =
        bookmarkDao.observeAll().map { entities -> entities.mapNotNull { it.toBookmark() } }

    override suspend fun add(bookId: Long, locator: Locator, chapterTitle: String?, snippet: String?, note: String?) {
        bookmarkDao.insert(
            BookmarkEntity(
                bookId = bookId,
                locatorJson = checkNotNull(converters.locatorToJson(locator)),
                chapterTitle = chapterTitle,
                snippet = snippet,
                progression = locator.locations.totalProgression?.toFloat()?.coerceIn(0f, 1f) ?: 0f,
                createdAt = clock.now(),
                note = note
            )
        )
    }

    override suspend fun delete(bookmarks: List<Bookmark>) = bookmarkDao.deleteByIds(bookmarks.map { it.id })

    override suspend fun restore(bookmarks: List<Bookmark>) = bookmarkDao.insertAll(
        bookmarks.map {
            BookmarkEntity(
                id = it.id,
                bookId = it.bookId,
                locatorJson = checkNotNull(converters.locatorToJson(it.locator)),
                chapterTitle = it.chapterTitle,
                snippet = it.snippet,
                progression = it.progression,
                createdAt = it.createdAt,
                note = it.note
            )
        }
    )

    private fun BookmarkEntity.toBookmark(): Bookmark? {
        val locator = converters.jsonToLocator(locatorJson) ?: return null
        return Bookmark(id, bookId, locator, chapterTitle, snippet, progression, createdAt, note)
    }
}
