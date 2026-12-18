package com.mowtiie.spinebound.domain.model

// What the library can be grouped by. Names are stored.
enum class GroupField { AUTHOR, PUBLISHER, SERIES, TAGS }

// Without a value every value of the field gets a section; with one the shelf is narrowed to the books that have
// it, and there are no sections.
data class GroupLevel(val field: GroupField, val value: String? = null)
