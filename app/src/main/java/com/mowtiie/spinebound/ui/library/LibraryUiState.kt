package com.mowtiie.spinebound.ui.library

import com.mowtiie.spinebound.domain.model.Book

data class LibraryUiState(val isLoading: Boolean = true, val books: List<Book> = emptyList()) {
    val isEmpty: Boolean get() = !isLoading && books.isEmpty()
}
