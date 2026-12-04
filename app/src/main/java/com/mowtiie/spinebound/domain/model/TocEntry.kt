package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator

// depth is 0 for top-level chapters.
data class TocEntry(val title: String, val depth: Int, val locator: Locator)
