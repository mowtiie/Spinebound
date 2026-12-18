package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

const val MIN_RATING = 1
const val MAX_RATING = 5

data class Book(
    val id: Long,
    val uri: String,
    val title: String,
    val author: String?,
    val description: String?,
    val publisher: String?,
    val language: String?,
    val coverPath: String?,
    val fileSize: Long,
    val addedAt: Long,
    val lastOpenedAt: Long?,
    val progression: Float,
    val locator: Locator?,
    val isFinished: Boolean,
    val isMissing: Boolean,
    val folderId: Long?,
    val isFavorite: Boolean = false,
    // 1 to 5; null when not rated.
    val rating: Int? = null,
    val series: String? = null,
    val seriesIndex: Double? = null,
    // The subjects the book declares, shown as tags.
    val subjects: List<String> = emptyList()
) {
    // The author line holds every author, joined with commas.
    val authors: List<String> get() = author.splitNames()

    val publishers: List<String> get() = publisher.splitNames()
}

private fun String?.splitNames(): List<String> =
    this?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
