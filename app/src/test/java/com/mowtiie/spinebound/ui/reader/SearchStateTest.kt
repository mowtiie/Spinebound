package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.SearchHit
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchStateTest {
    @Test
    fun `asks for a word until there is one to search`() {
        assertEquals(SearchContent.PROMPT, SearchState().content)
        assertEquals(SearchContent.PROMPT, SearchState(query = "  ").content)
        assertEquals(SearchContent.TOO_SHORT, SearchState(query = "a ").content)
    }

    @Test
    fun `the hint does not come back while a search is about to run or running`() {
        assertEquals(SearchContent.PENDING, SearchState(query = "ab").content)
        assertEquals(SearchContent.PENDING, SearchState(query = "a", isSearching = true).content)
    }

    @Test
    fun `says how a search went`() {
        assertEquals(SearchContent.NO_RESULTS, SearchState(query = "ab", isDone = true).content)
        assertEquals(SearchContent.FAILED, SearchState(query = "ab", hasFailed = true).content)
        assertEquals(SearchContent.RESULTS, SearchState(query = "ab", groups = listOf(group())).content)
        assertEquals(
            SearchContent.RESULTS,
            SearchState(query = "ab", hasFailed = true, groups = listOf(group())).content
        )
        // Cleared after a failure, it asks again.
        assertEquals(SearchContent.PROMPT, SearchState(hasFailed = true).content)
    }

    private fun group() = SearchGroup(
        title = null,
        hits = listOf(
            SearchHit(Locator(href = checkNotNull(Url("a.xhtml")), mediaType = MediaType.XHTML), "", "ab", "")
        )
    )
}
