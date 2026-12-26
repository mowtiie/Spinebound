package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.BookFields
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.domain.model.CoverProvider
import com.mowtiie.spinebound.domain.model.CoverQuery
import com.mowtiie.spinebound.domain.model.OnlineCoverResult
import com.mowtiie.spinebound.domain.model.ReadingSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map

class FakeBookRepository : BookRepository {
    private val books = MutableSharedFlow<List<Book>>(replay = 1)
    val calls = mutableListOf<String>()
    var relocateResult = RelocateResult.RELOCATED
    var fullCover: ByteArray? = null

    suspend fun emit(value: List<Book>) = books.emit(value)

    override fun observeBooks(): Flow<List<Book>> = books

    override fun observeBook(id: Long): Flow<Book?> = books.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun emptyLibrary() {
        calls += "emptyLibrary"
    }

    override fun displayLocation(uri: String): String = "path of $uri"

    override suspend fun remove(ids: Set<Long>) {
        calls += "remove $ids"
    }

    override suspend fun restore(ids: Set<Long>) {
        calls += "restore $ids"
    }

    override suspend fun purgeRemoved(ids: Set<Long>?) {
        calls += "purge $ids"
    }

    override suspend fun setFinished(ids: Set<Long>, finished: Boolean) {
        calls += "finished $ids $finished"
    }

    override suspend fun setFavorite(ids: Set<Long>, favorite: Boolean) {
        calls += "favorite $ids $favorite"
    }

    override suspend fun setRating(ids: Set<Long>, rating: Int?) {
        calls += "rating $ids $rating"
    }

    // What the books were like before, handed back for Undo.
    var snapshots = emptyList<ReadingSnapshot>()

    override suspend fun setReadingStatus(ids: Set<Long>, status: BookStatus): List<ReadingSnapshot> {
        calls += "status $ids $status"
        return snapshots
    }

    override suspend fun setReadingStatusAuto(ids: Set<Long>) {
        calls += "status auto $ids"
    }

    override suspend fun restoreReadingStates(snapshots: List<ReadingSnapshot>) {
        calls += "restore states ${snapshots.map { it.bookId }}"
    }

    override suspend fun loadFullCover(id: Long): ByteArray? {
        calls += "full cover $id"
        return fullCover
    }

    var saveResult = true
    val savedEdits = mutableListOf<Triple<Long, BookFields, CoverChange>>()

    override suspend fun saveEdits(id: Long, fields: BookFields, cover: CoverChange): Boolean {
        calls += "edits $id"
        savedEdits += Triple(id, fields, cover)
        return saveResult
    }

    var onlineCover: OnlineCoverResult = OnlineCoverResult.NotFound

    val coverQueries = mutableListOf<Pair<CoverProvider, CoverQuery>>()

    override suspend fun findOnlineCover(provider: CoverProvider, query: CoverQuery): OnlineCoverResult {
        calls += "find cover $provider"
        coverQueries += provider to query
        return onlineCover
    }

    override suspend fun findCoverFromLink(link: String): OnlineCoverResult {
        calls += "find cover from $link"
        return onlineCover
    }

    var coverSaved = true

    override suspend fun saveCoverImage(id: Long): Boolean {
        calls += "save cover $id"
        return coverSaved
    }

    override suspend fun relocate(id: Long, uri: String): RelocateResult {
        calls += "relocate $id $uri"
        return relocateResult
    }
}

fun testBook(
    id: Long = 1,
    title: String = "Middlemarch",
    author: String? = "George Eliot",
    addedAt: Long = id,
    lastOpenedAt: Long? = null,
    isFinished: Boolean = false,
    isFavorite: Boolean = false,
    rating: Int? = null,
    publisher: String? = null,
    language: String? = "en",
    description: String? = null,
    series: String? = null,
    seriesIndex: Double? = null,
    subjects: List<String> = emptyList()
) = Book(
    id = id,
    uri = "content://books/$id",
    title = title,
    author = author,
    description = description,
    publisher = publisher,
    language = language,
    coverPath = null,
    fileSize = 1024,
    addedAt = addedAt,
    lastOpenedAt = lastOpenedAt,
    progression = 0f,
    locator = null,
    isFinished = isFinished,
    isMissing = false,
    folderId = null,
    isFavorite = isFavorite,
    rating = rating,
    series = series,
    seriesIndex = seriesIndex,
    subjects = subjects
)
