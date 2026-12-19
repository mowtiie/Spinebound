package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.importer.CoverExporter
import com.mowtiie.spinebound.data.importer.CoverImageReader
import com.mowtiie.spinebound.data.importer.CoverStore
import com.mowtiie.spinebound.data.network.FetchedCover
import com.mowtiie.spinebound.data.network.OnlineCoverFinder
import com.mowtiie.spinebound.data.readium.PublicationMetadata
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.domain.model.CoverProvider
import com.mowtiie.spinebound.domain.model.CoverQuery

class FakeMetadataReader : PublicationMetadataReader {
    private val books = mutableMapOf<String, PublicationMetadata>()

    fun add(
        uri: String,
        title: String? = "Middlemarch",
        author: String? = "George Eliot",
        cover: ByteArray? = null,
        series: String? = null,
        seriesIndex: Double? = null,
        subjects: List<String> = emptyList(),
        subtitle: String? = null,
        isbn: String? = null,
        publishedAt: Long? = null,
        translator: String? = null
    ) {
        books[uri] = PublicationMetadata(
            title = title,
            author = author,
            description = null,
            publisher = null,
            language = "en",
            cover = cover,
            series = series,
            seriesIndex = seriesIndex,
            subjects = subjects,
            subtitle = subtitle,
            isbn = isbn,
            publishedAt = publishedAt,
            translator = translator
        )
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

    override suspend fun save(cover: ByteArray): String? =
        if (isFull) null else "covers/${count++}.jpg".also { saved[it] = cover }

    override suspend fun exists(path: String): Boolean = path !in lost && path !in deleted

    // Pictures by path, as saved.
    val saved = mutableMapOf<String, ByteArray>()

    override suspend fun read(path: String): ByteArray? = saved[path]

    override suspend fun saveDraft(cover: ByteArray): String? =
        if (isFull) null else "file:///drafts/${count++}.jpg".also { saved[it] = cover }

    override suspend fun delete(path: String) {
        deleted += path
    }
}

class FakeCoverImageReader : CoverImageReader {
    // Pictures by source; one that is not here cannot be read.
    val pictures = mutableMapOf<String, ByteArray>()

    override suspend fun read(source: String): ByteArray? = pictures[source]
}

class FakeCoverExporter : CoverExporter {
    // What was saved, by name.
    val exported = mutableMapOf<String, ByteArray>()
    var canWrite = true

    override suspend fun save(name: String, jpeg: ByteArray): Boolean {
        if (canWrite) exported[name] = jpeg
        return canWrite
    }
}

class FakeOnlineCoverFinder : OnlineCoverFinder {
    // Answers by provider; one that is not here has no cover.
    val answers = mutableMapOf<CoverProvider, FetchedCover>()
    val asked = mutableListOf<Pair<CoverProvider, CoverQuery>>()

    // Answers by link.
    val links = mutableMapOf<String, FetchedCover>()
    val fetched = mutableListOf<String>()

    override suspend fun find(provider: CoverProvider, query: CoverQuery): FetchedCover {
        asked += provider to query
        return answers[provider] ?: FetchedCover.NotFound
    }

    override suspend fun fetch(link: String): FetchedCover {
        fetched += link
        return links[link] ?: FetchedCover.NotFound
    }
}
