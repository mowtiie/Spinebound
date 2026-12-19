package com.mowtiie.spinebound.domain.model

// Where a cover can be looked up. A new one is a source in data/network and a line in the editor's menu.
enum class CoverProvider { OPEN_LIBRARY, APPLE_BOOKS }

// What is known about a book, to look its cover up with. The ISBN is tried first, then the title and author.
data class CoverQuery(val isbn: String?, val title: String, val author: String?)

// A link has to be a web address that is safe to fetch: https, with a host.
fun isImageLink(text: String): Boolean {
    val link = text.trim()
    if (!link.startsWith("https://", ignoreCase = true) || link.any { it.isWhitespace() }) return false
    return runCatching { java.net.URI(link).host }.getOrNull()?.isNotEmpty() == true
}
