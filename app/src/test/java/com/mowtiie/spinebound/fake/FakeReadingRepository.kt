package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.repository.OpenResult
import com.mowtiie.spinebound.data.repository.ReadingRepository
import com.mowtiie.spinebound.domain.model.SearchHit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

// Needs Robolectric, which supplies the JSON classes.
fun testLocator(href: String = "c0.xhtml", progression: Double = 0.0, title: String? = null): Locator = checkNotNull(
    Locator.fromJSON(
        JSONObject()
            .put("href", href)
            .put("type", "application/xhtml+xml")
            .put("title", title)
            .put("locations", JSONObject().put("totalProgression", progression))
    )
)

class FakeReadingRepository : ReadingRepository {
    var result: OpenResult = OpenResult.Opened("session", "Middlemarch", emptyList(), null)
    val saved = mutableListOf<Locator>()
    val finished = mutableListOf<Long>()
    val closed = mutableListOf<String>()

    override suspend fun open(bookId: Long): OpenResult = result

    override suspend fun locate(sessionId: String, progression: Float): Locator =
        testLocator(progression = progression.toDouble())

    // What each search emits. Replace to fail or to hold results back.
    var matches: (String) -> Flow<List<SearchHit>> = { flowOf() }
    val searches = mutableListOf<String>()

    override fun search(sessionId: String, query: String): Flow<List<SearchHit>> {
        searches += query
        return matches(query)
    }

    override fun savePosition(bookId: Long, sessionId: String, position: Locator) {
        saved += position
    }

    override fun markFinished(bookId: Long) {
        finished += bookId
    }

    override fun close(sessionId: String) {
        closed += sessionId
    }
}
