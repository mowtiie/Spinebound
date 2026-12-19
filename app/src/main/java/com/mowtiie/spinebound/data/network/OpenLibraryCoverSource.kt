package com.mowtiie.spinebound.data.network

import com.mowtiie.spinebound.domain.model.CoverQuery
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

interface CoverSource {
    suspend fun find(query: CoverQuery): FetchedCover
}

// Open Library finds a cover by ISBN, and by title and author through its search. The address is a parameter so
// that tests can point it at a server of their own.
class OpenLibraryCoverSource(
    private val http: CoverHttpClient,
    private val coversUrl: String,
    private val searchUrl: String
) : CoverSource {
    @Inject
    constructor(http: CoverHttpClient) : this(http, COVERS_URL, SEARCH_URL)

    @Serializable
    private class SearchResult(val docs: List<Doc> = emptyList())

    @Serializable
    private class Doc(@SerialName("cover_i") val coverId: Long? = null)

    override suspend fun find(query: CoverQuery): FetchedCover {
        if (query.isbn != null) {
            // Without a default, a book with no cover is a 404 and not a picture of nothing.
            val byIsbn = http.image("$coversUrl/b/isbn/${query.isbn}-L.jpg?default=false")
            if (byIsbn !is FetchedCover.NotFound) return byIsbn
        }
        if (query.title.isBlank()) return FetchedCover.NotFound
        val search = buildString {
            append("$searchUrl/search.json?title=${query.title.encoded()}&limit=$SEARCH_LIMIT&fields=cover_i")
            query.author?.let { append("&author=${it.encoded()}") }
        }
        val body = http.text(search) ?: return FetchedCover.Failed
        val coverId = try {
            JSON.decodeFromString<SearchResult>(body).docs.firstNotNullOfOrNull { it.coverId }
        } catch (_: SerializationException) {
            return FetchedCover.Failed
        } ?: return FetchedCover.NotFound
        return http.image("$coversUrl/b/id/$coverId-L.jpg?default=false")
    }

    private fun String.encoded(): String = URLEncoder.encode(trim(), Charsets.UTF_8.name())

    companion object {
        const val COVERS_URL = "https://covers.openlibrary.org"
        const val SEARCH_URL = "https://openlibrary.org"
        private const val SEARCH_LIMIT = 5
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}
