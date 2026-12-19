package com.mowtiie.spinebound.data.network

import com.mowtiie.spinebound.domain.model.CoverQuery
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// The Apple Books store's search needs no account. Its ISBN matching is loose, so a result counts only when its title
// is the book's.
class AppleBooksCoverSource(private val http: CoverHttpClient, private val baseUrl: String) : CoverSource {
    @Inject
    constructor(http: CoverHttpClient) : this(http, BASE_URL)

    @Serializable
    private class SearchResult(val results: List<Item> = emptyList())

    @Serializable
    private class Item(val trackName: String? = null, val artworkUrl100: String? = null)

    override suspend fun find(query: CoverQuery): FetchedCover {
        val terms = listOfNotNull(query.isbn, "${query.title} ${query.author.orEmpty()}".trim().ifEmpty { null })
        for (term in terms) {
            val body = http.text("$baseUrl/search?term=${term.encoded()}&entity=ebook&limit=$SEARCH_LIMIT")
                ?: return FetchedCover.Failed
            val items = try {
                JSON.decodeFromString<SearchResult>(body).results
            } catch (_: SerializationException) {
                return FetchedCover.Failed
            }
            val artwork = items.firstOrNull { it.artworkUrl100 != null && isTitleOf(it.trackName, query.title) }
                ?.artworkUrl100 ?: continue
            val cover = http.image(larger(artwork))
            if (cover !is FetchedCover.NotFound) return cover
        }
        return FetchedCover.NotFound
    }

    private fun isTitleOf(found: String?, wanted: String): Boolean {
        val a = found.orEmpty().simplified()
        val b = wanted.simplified()
        return a.isNotEmpty() && b.isNotEmpty() && (a.contains(b) || b.contains(a))
    }

    private fun String.simplified() = lowercase().filter { it.isLetterOrDigit() }

    private fun String.encoded(): String = URLEncoder.encode(this, Charsets.UTF_8.name())

    companion object {
        const val BASE_URL = "https://itunes.apple.com"
        private const val SEARCH_LIMIT = 5
        private const val ARTWORK_SIZE = 1200
        private val JSON = Json { ignoreUnknownKeys = true }
        private val SIZE_SUFFIX = Regex("/\\d+x\\d+bb\\.(jpg|jpeg|png)$", RegexOption.IGNORE_CASE)

        // The address is of a small picture; the same one is served at the size asked for in its name.
        internal fun larger(artwork: String): String =
            SIZE_SUFFIX.replace(artwork) { "/${ARTWORK_SIZE}x${ARTWORK_SIZE}bb.${it.groupValues[1]}" }
    }
}
