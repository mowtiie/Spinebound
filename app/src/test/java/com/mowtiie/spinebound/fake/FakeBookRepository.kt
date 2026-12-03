package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.BookRepository
import com.mowtiie.spinebound.domain.model.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeBookRepository : BookRepository {
    private val books = MutableSharedFlow<List<Book>>(replay = 1)

    suspend fun emit(value: List<Book>) = books.emit(value)

    override fun observeBooks(): Flow<List<Book>> = books
}
