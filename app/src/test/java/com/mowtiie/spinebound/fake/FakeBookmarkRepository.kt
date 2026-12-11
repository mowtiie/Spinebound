package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.BookmarkRepository
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.READING_ORDER
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.readium.r2.shared.publication.Locator

class FakeBookmarkRepository : BookmarkRepository {
    val bookmarks = MutableStateFlow(emptyList<Bookmark>())
    private var lastId = 0L

    override fun observe(bookId: Long): Flow<List<Bookmark>> =
        bookmarks.map { all -> all.filter { it.bookId == bookId }.sortedWith(READING_ORDER) }

    override fun observeAll(): Flow<List<Bookmark>> = bookmarks

    override suspend fun add(bookId: Long, locator: Locator, chapterTitle: String?, snippet: String?, note: String?) {
        val progression = locator.locations.totalProgression?.toFloat() ?: 0f
        val added = Bookmark(++lastId, bookId, locator, chapterTitle, snippet, progression, createdAt = 1, note = note)
        bookmarks.update { it + added }
    }

    override suspend fun delete(bookmarks: List<Bookmark>) = this.bookmarks.update { it - bookmarks.toSet() }

    override suspend fun restore(bookmarks: List<Bookmark>) = this.bookmarks.update { it + bookmarks }
}
