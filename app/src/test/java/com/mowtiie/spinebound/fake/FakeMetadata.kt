package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.importer.CoverStore
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader

class FakeMetadataReader : PublicationMetadataReader {
    private val books = mutableMapOf<String, PublicationMetadata>()

    fun add(
        uri: String,
        title: String? = "Middlemarch",
        author: String? = "George Eliot",
        cover: ByteArray? = null,
        series: String? = null,
        seriesIndex: Double? = null,
        subjects: List<String> = emptyList()
    ) {
        books[uri] = PublicationMetadata(title, author, null, null, "en", cover, series, seriesIndex, subjects)
    }

    // Unknown URIs behave like broken files.
    override suspend fun read(uri: String): PublicationMetadata? = books[uri]

    override suspend fun readCover(uri: String, maxWidth: Int, maxHeight: Int): ByteArray? = books[uri]?.cover
}

class FakeCoverStore : CoverStore {
    val deleted = mutableListOf<String>()

    // Files that have gone without being deleted by the app, as after a restore.
    val lost = mutableSetOf<String>()
    private var count = 0

    var isFull = false

    override suspend fun save(cover: ByteArray): String? = if (isFull) null else "covers/${count++}.jpg"

    override suspend fun exists(path: String): Boolean = path !in lost && path !in deleted

    override suspend fun delete(path: String) {
        deleted += path
    }
}
