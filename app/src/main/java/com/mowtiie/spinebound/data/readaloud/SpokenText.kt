package com.mowtiie.spinebound.data.readaloud

import kotlin.math.abs
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.content.Content
import org.readium.r2.shared.publication.services.content.content

// Shorter than this, the start of the words found at the end of a sentence could be chance.
private const val TAIL_LENGTH = 8

// How much of each text is enough to tell one place in a paragraph from another.
private const val MATCHED_LENGTH = 24

// Whether this sentence is where the selected words, or the words at the top of the screen, begin.
internal fun Locator.holdsStartOf(selection: Locator): Boolean {
    val sentence = text.highlight?.collapsed() ?: return false
    val chosen = selection.text.highlight?.takeIf { it.isNotBlank() } ?: return true
    // With what follows them, since a single chosen word is found in many places.
    val wanted = (chosen + selection.text.after.orEmpty()).collapsed().trim().take(MATCHED_LENGTH)
    val before = text.before?.collapsed().orEmpty()
    val after = text.after?.collapsed().orEmpty()
    val leading = selection.text.before?.collapsed().orEmpty().takeLast(MATCHED_LENGTH)
    val whole = sentence + after
    // Every paragraph of a file is gone through, so nothing long is copied for each place tried.
    return sentence.indices.any { start ->
        (whole.startsWith(wanted, start) || whole.endsAsStartOf(wanted, start)) &&
            sentence.endingAt(start, before).agreesWith(leading)
    }
}

// The words may run on past the sentence, or past the little that is known to follow it.
private fun String.endsAsStartOf(wanted: String, start: Int): Boolean {
    if (length - start > wanted.length + 1) return false
    val tail = substring(start).trim()
    return (start == 0 || tail.length >= TAIL_LENGTH) && tail.isNotEmpty() && wanted.startsWith(tail)
}

// What comes just ahead of start, as much as is compared.
private fun String.endingAt(start: Int, before: String): String {
    val own = substring((start - MATCHED_LENGTH - 1).coerceAtLeast(0), start)
    return if (start > MATCHED_LENGTH) own else before.takeLast(MATCHED_LENGTH) + own
}

// The paragraph holding the words, as the speech engine's own reading of the file names it. The page's selector
// comes from the browser, which need not have read the file the same way.
@OptIn(ExperimentalReadiumApi::class)
internal suspend fun Publication.placeInContent(from: Locator): Locator {
    val fileStart = Locator(href = from.href, mediaType = from.mediaType)
    val elements = content(fileStart)?.iterator() ?: return from
    // The nearest to where the page is, of the paragraphs holding the words. Failing those, of all of them:
    // the two measures of a place differ, but that is still closer than the head of the file.
    val at = from.locations.progression ?: 0.0
    fun Locator.distance() = abs((locations.progression ?: 0.0) - at)
    val hasWords = !from.text.highlight.isNullOrBlank()
    var holding: Locator? = null
    var nearest: Locator? = null
    while (true) {
        val element = elements.nextOrNull() ?: break
        if (element.locator.href != from.href) break
        if (element !is Content.TextElement) continue
        val place = element.locator
        if (nearest == null || place.distance() < nearest.distance()) nearest = place
        val isCloser = holding == null || place.distance() < holding.distance()
        if (hasWords && isCloser && place.holdsStartOf(from)) holding = place
    }
    return holding ?: nearest ?: from
}

// A selector naming a namespaced element is one the browser cannot follow. The text around the sentence finds it.
internal fun Locator.usableOnPage(): Locator {
    val selector = locations.otherLocations["cssSelector"] as? String ?: return this
    if ('|' !in selector) return this
    return copy(locations = locations.copy(otherLocations = locations.otherLocations - "cssSelector"))
}

// Either may have been cut shorter than the other.
private fun String.agreesWith(other: String): Boolean {
    val mine = trimEnd()
    val theirs = other.trimEnd()
    return mine.endsWith(theirs) || theirs.endsWith(mine)
}

private fun String.collapsed() = replace(WHITESPACE, " ")

private val WHITESPACE = Regex("\\s+")
