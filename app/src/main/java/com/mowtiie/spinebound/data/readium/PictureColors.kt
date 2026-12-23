package com.mowtiie.spinebound.data.readium

import java.util.Base64

// Readium inverts pictures on pages a book marks as title pages, for lettering printed black on white. Light
// novels mark their illustrations and maps that way too, which turns them into negatives at night. No reader
// preference covers this. Small "gaiji" characters stay inverted, or they would vanish into the dark page.
// Linked, not written into the page: search reads the text of every element, so the rules would turn up as matches.
// The namespace prefix makes an ordinary stylesheet link to a page read as XHTML. A plain "<link" would tell Readium
// the book has styles of its own, and it would leave out its default stylesheet.
private const val CSS =
    ":root[style*=\"readium-night-on\"] img:not([class*=\"gaiji\"]):not(#_) " +
        "{ -webkit-filter: none !important; filter: none !important; }"

private val LINK = "<sb:link xmlns:sb=\"http://www.w3.org/1999/xhtml\" rel=\"stylesheet\" type=\"text/css\" " +
    "href=\"data:text/css;base64,${Base64.getEncoder().encodeToString(CSS.toByteArray())}\"/>"

private val HEAD_END = Regex("""</head\s*>""", RegexOption.IGNORE_CASE)

// Latin-1 maps every byte to one character and back, so whatever encoding the page uses comes through intact.
fun keepPictureColors(page: ByteArray): ByteArray {
    val text = page.toString(Charsets.ISO_8859_1)
    val end = HEAD_END.find(text) ?: return page
    return StringBuilder(text).insert(end.range.first, LINK).toString().toByteArray(Charsets.ISO_8859_1)
}
