package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

data class Bookmark(
    val id: Long,
    val bookId: Long,
    val locator: Locator,
    val chapterTitle: String?,
    val snippet: String?,
    val progression: Float,
    val createdAt: Long
)
