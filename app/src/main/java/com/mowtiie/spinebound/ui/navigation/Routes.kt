package com.mowtiie.spinebound.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object Library

@Serializable
data class BookDetails(val bookId: Long, val fromReader: Boolean = false)

@Serializable
data class EditBook(val bookId: Long)

@Serializable
// bookmarkId: open at that bookmark's page instead of the saved place.
data class Reader(
    val bookId: Long,
    val openBookmarks: Boolean = false,
    val bookmarkId: Long? = null,
    // Or at a highlight's passage.
    val highlightId: Long? = null
)

@Serializable
data object Notebook

@Serializable
data object History

@Serializable
data object ReaderControls

@Serializable
data object ReaderToolbarSettings

@Serializable
data object Settings

@Serializable
data object License

@Serializable
data object WatchedFolders
