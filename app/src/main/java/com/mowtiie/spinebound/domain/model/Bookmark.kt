package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

data class Bookmark(
    val id: Long,
    val bookId: Long,
    val locator: Locator,
    val chapterTitle: String?,
    val snippet: String?,
    val progression: Float,
    val createdAt: Long,
    val note: String? = null
)

// The whole-book progression is only as fine as Readium's position list, so several pages can share one.
val READING_ORDER: Comparator<Bookmark> = compareBy({ it.progression }, { it.locator.locations.progression })
