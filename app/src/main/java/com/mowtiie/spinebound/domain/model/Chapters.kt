package com.mowtiie.spinebound.domain.model

import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

// Where the chapters that begin inside the file on screen are. before is the last one that starts ahead of the
// screen, empty when none does.
data class ChapterAnchors(val before: String, val onScreen: List<String>)

// The element of the file that a contents entry points at. Null when it points at the file as a whole.
val TocEntry.anchor: String?
    get() = (locator.locations.fragments.firstOrNull() ?: locator.href.fragment)?.removePrefix("#")

// Several entries can share a file, so the title decides between them when it matches. A file without an
// entry of its own belongs to the chapter that started last before it in reading order, which is not always
// the order the contents list uses.
fun List<TocEntry>.indexOfChapter(
    locator: Locator,
    readingOrder: List<Url> = emptyList(),
    anchors: ChapterAnchors? = null,
    // The entry last gone to, which stays the chapter while its heading is in view.
    chosen: Int? = null
): Int? {
    val inSameFile = indices.filter { this[it].isIn(locator.href) }
    if (anchors != null && inSameFile.isNotEmpty()) {
        fun entry(anchor: String) = inSameFile.lastOrNull { this[it].anchor == anchor }
        val wanted = chosen?.takeIf { it in inSameFile }
        if (wanted != null && this[wanted].anchor in anchors.onScreen) return wanted
        anchors.onScreen.lastOrNull()?.let(::entry)?.let { return it }
        entry(anchors.before)?.let { return it }
        // Ahead of the file's first heading: still in what came before it.
        inSameFile.lastOrNull { this[it].anchor == null }?.let { return it }
    } else {
        val own = inSameFile.lastOrNull { this[it].title == locator.title } ?: inSameFile.firstOrNull()
        if (own != null) return own
    }
    val current = readingOrder.indexOf(locator.href.removeFragment())
    val starts = indices.associateWith { readingOrder.indexOf(this[it].locator.href.removeFragment()) }
    return indices.reversed().filter { starts.getValue(it) in 0 until current }.maxByOrNull { starts.getValue(it) }
}

fun TocEntry.isIn(href: Url): Boolean = locator.href.removeFragment() == href.removeFragment()

fun List<TocEntry>.hasAnchorsIn(href: Url): Boolean = any { it.isIn(href) && it.anchor != null }
