package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

// A passage the reader marked, with the words that were selected and an optional note of their own.
data class Highlight(
    val id: Long,
    val bookId: Long,
    val locator: Locator,
    val text: String,
    val color: HighlightColor,
    val note: String?,
    val progression: Float,
    val createdAt: Long,
    val style: HighlightStyle = HighlightStyle.HIGHLIGHT
)
