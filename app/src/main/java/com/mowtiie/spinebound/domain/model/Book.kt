package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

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
    val folderId: Long?
)
