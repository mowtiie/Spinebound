package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

// One match in a book, with the text around it on a single line.
data class SearchHit(val locator: Locator, val before: String, val match: String, val after: String)
