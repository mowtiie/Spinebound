package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

// A book's reading state as it was, so that changing it by hand can be undone.
data class ReadingSnapshot(
    val bookId: Long,
    val isFinished: Boolean,
    val lastOpenedAt: Long?,
    val progression: Float,
    val locator: Locator?
)
