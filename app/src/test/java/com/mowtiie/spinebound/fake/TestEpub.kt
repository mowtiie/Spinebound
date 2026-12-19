package com.mowtiie.spinebound.fake

import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// A small but valid EPUB 3 with the given chapters, each listed in the table of contents.
fun writeTestEpub(
    file: File,
    chapters: List<String> = listOf("One", "Two"),
    creators: String = "<dc:creator>George Eliot</dc:creator>",
    // More of the package's metadata, such as a series or subjects.
    extraMetadata: String = "",
    // What the package says the book is, such as an ISBN.
    identifier: String = "urn:test",
    // Extra files, listed in the manifest by their extension. None is declared as a cover.
    images: Map<String, ByteArray> = emptyMap(),
    firstPage: String? = null,
    // The pages' head element, which they do without unless a test needs one.
    head: String = ""
): File {
    ZipOutputStream(file.outputStream()).use { zip ->
        // The mimetype entry has to come first and be stored uncompressed.
        val mimeType = "application/epub+zip".toByteArray()
        zip.putNextEntry(
            ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeType.size.toLong()
                crc = CRC32().apply { update(mimeType) }.value
            }
        )
        zip.write(mimeType)
        fun entry(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray())
        }
        entry(
            "META-INF/container.xml",
            """<?xml version="1.0"?><container version="1.0" """ +
                """xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles>""" +
                """<rootfile full-path="content.opf" media-type="application/oebps-package+xml"/>""" +
                """</rootfiles></container>"""
        )
        val items = chapters.indices.joinToString("") {
            """<item id="c$it" href="c$it.xhtml" media-type="application/xhtml+xml"/>"""
        }
        val pictures = images.keys.withIndex().joinToString("") { (index, name) ->
            """<item id="i$index" href="$name" media-type="image/png"/>"""
        }
        val spine = chapters.indices.joinToString("") { """<itemref idref="c$it"/>""" }
        entry(
            "content.opf",
            """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" """ +
                """unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/">""" +
                """<dc:identifier id="id">$identifier</dc:identifier><dc:title>Middlemarch</dc:title>""" +
                creators + extraMetadata + """<dc:publisher>Blackwood</dc:publisher>""" +
                """<dc:language>en</dc:language>""" +
                """<dc:description>&lt;p&gt;A study of provincial life.&lt;/p&gt;</dc:description>""" +
                """</metadata><manifest><item id="nav" href="nav.xhtml" """ +
                """media-type="application/xhtml+xml" properties="nav"/>$items$pictures</manifest>""" +
                """<spine>$spine</spine></package>"""
        )
        val links = chapters.withIndex().joinToString("") { (index, title) ->
            """<li><a href="c$index.xhtml">$title</a></li>"""
        }
        entry(
            "nav.xhtml",
            """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">""" +
                """<body><nav epub:type="toc"><ol>$links</ol></nav></body></html>"""
        )
        images.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
        }
        chapters.indices.forEach {
            val text = "<p>Some words to read.</p>".repeat(200)
            val body = if (it == 0 && firstPage != null) firstPage else text
            entry("c$it.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml">$head<body>$body</body></html>""")
        }
    }
    return file
}
