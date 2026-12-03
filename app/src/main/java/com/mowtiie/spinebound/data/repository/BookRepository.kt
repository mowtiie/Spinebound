package com.mowtiie.spinebound.data.repository

import com.mowtiie.spinebound.core.DefaultDispatcher
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.domain.model.Book
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
}

class DefaultBookRepository @Inject constructor(
    private val bookDao: BookDao,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher
) : BookRepository {
    override fun observeBooks(): Flow<List<Book>> = bookDao.observeAll()
        .map { books -> books.map { it.toBook() } }
        .flowOn(dispatcher)
}

private fun BookEntity.toBook() = Book(
    id = id,
    uri = uri,
    title = title,
    author = author,
    description = description,
    publisher = publisher,
    language = language,
    coverPath = coverPath,
    fileSize = fileSize,
    addedAt = addedAt,
    lastOpenedAt = lastOpenedAt,
    progression = progression,
    locator = locator,
    isFinished = isFinished,
    isMissing = isMissing,
    folderId = folderId
)
