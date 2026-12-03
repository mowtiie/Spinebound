package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.importer.CoverStore
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader

class FakeMetadataReader : PublicationMetadataReader {
    private val books = mutableMapOf<String, PublicationMetadata>()

    fun add(uri: String, title: String? = "Middlemarch", author: String? = "George Eliot", cover: ByteArray? = null) {
        books[uri] = PublicationMetadata(title, author, null, null, "en", cover)
    }

    // Unknown URIs behave like broken files.
    override suspend fun read(uri: String): PublicationMetadata? = books[uri]
}

class FakeCoverStore : CoverStore {
    val deleted = mutableListOf<String>()
    private var count = 0

    override suspend fun save(cover: ByteArray): String = "covers/${count++}.jpg"

    override suspend fun delete(path: String) {
        deleted += path
    }
}
