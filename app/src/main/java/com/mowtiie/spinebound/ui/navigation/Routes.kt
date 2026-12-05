package com.mowtiie.spinebound.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object Library

@Serializable
data class BookDetails(val bookId: Long, val fromReader: Boolean = false)

@Serializable
data class Reader(val bookId: Long, val openBookmarks: Boolean = false)

@Serializable
data object Settings

@Serializable
data object License

@Serializable
data object WatchedFolders
