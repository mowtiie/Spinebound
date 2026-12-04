package com.mowtiie.spinebound.data.readium

// Readium inverts pictures on pages a book marks as title pages, for lettering printed black on white. Light
// novels mark their illustrations and maps that way too, which turns them into negatives at night. No reader
// preference covers this. Small "gaiji" characters stay inverted, or they would vanish into the dark page.
// Written with a namespace prefix, which a page read as XHTML treats as an ordinary style element. A plain
// "<style" would tell Readium the book has styles of its own, and it would leave out its default stylesheet.
private const val STYLE = "<sb:style xmlns:sb=\"http://www.w3.org/1999/xhtml\" type=\"text/css\">" +
    ":root[style*=\"readium-night-on\"] img:not([class*=\"gaiji\"]):not(#_) " +
    "{ -webkit-filter: none !important; filter: none !important; }</sb:style>"

private val HEAD_END = Regex("""</head\s*>""", RegexOption.IGNORE_CASE)

// Latin-1 maps every byte to one character and back, so whatever encoding the page uses comes through intact.
fun keepPictureColors(page: ByteArray): ByteArray {
    val text = page.toString(Charsets.ISO_8859_1)
    val end = HEAD_END.find(text) ?: return page
    return StringBuilder(text).insert(end.range.first, STYLE).toString().toByteArray(Charsets.ISO_8859_1)
}
