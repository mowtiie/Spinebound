package com.mowtiie.spinebound.ui.reader

import com.mowtiie.spinebound.domain.model.SearchHit

const val SEARCH_RESULT_LIMIT = 500

// A shorter query is not searched as it is typed; it waits for the keyboard's search button.
internal const val SEARCH_MIN_LENGTH = 2

// What the panel under the search field has to say. PENDING is a search about to run or running, with nothing yet.
enum class SearchContent { PROMPT, TOO_SHORT, PENDING, NO_RESULTS, FAILED, RESULTS }

// Matches of one chapter that follow each other. title is null before the first chapter in the contents.
data class SearchGroup(val title: String?, val hits: List<SearchHit>)

// Kept until the reader is left, so that search reopens where it was.
data class SearchState(
    val isOpen: Boolean = false,
    val query: String = "",
    // Counts the searches run, so the list starts from the top for each new one.
    val number: Int = 0,
    val groups: List<SearchGroup> = emptyList(),
    val isSearching: Boolean = false,
    // A search of the current query has finished, so having no groups means there are no matches.
    val isDone: Boolean = false,
    val isCapped: Boolean = false,
    val hasFailed: Boolean = false
) {
    val count: Int get() = groups.sumOf { it.hits.size }

    val content: SearchContent
        get() = when {
            query.isBlank() -> SearchContent.PROMPT

            // Matches found before a failure stay, under a line saying it failed.
            count > 0 -> SearchContent.RESULTS

            hasFailed -> SearchContent.FAILED

            isDone -> SearchContent.NO_RESULTS

            !isSearching && query.trim().length < SEARCH_MIN_LENGTH -> SearchContent.TOO_SHORT

            else -> SearchContent.PENDING
        }
}

// Adds matches in reading order, extending the last group while the chapter stays the same.
fun List<SearchGroup>.adding(hits: List<SearchHit>, titleOf: (SearchHit) -> String?): List<SearchGroup> {
    val groups = toMutableList()
    hits.forEach { hit ->
        val title = titleOf(hit)
        val last = groups.lastOrNull()
        if (last != null && last.title == title) {
            groups[groups.lastIndex] = last.copy(hits = last.hits + hit)
        } else {
            groups += SearchGroup(title, listOf(hit))
        }
    }
    return groups
}
