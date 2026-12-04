package com.mowtiie.spinebound.data.readium

import android.util.Xml
import java.io.ByteArrayInputStream
import javax.inject.Inject
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.use
import org.xmlpull.v1.XmlPullParser

// Readium lists every dc:creator as an author, even those the book declares to be an illustrator or translator.
// This reads the declared roles from the package document.
class AuthorRoles @Inject constructor() {
    // Null when the package document cannot be read or names no author.
    suspend fun authors(publication: Publication): String? {
        val container = publication.readEntry("META-INF/container.xml") ?: return null
        val packagePath = packagePath(container) ?: return null
        val packageDocument = publication.readEntry(packagePath) ?: return null
        return authorsIn(packageDocument).joinToString().ifEmpty { null }
    }

    private suspend fun Publication.readEntry(path: String): ByteArray? {
        val url = Url.fromDecodedPath(path) ?: return null
        return get(url)?.use { resource -> resource.read().getOrElse { null } }
    }

    private fun packagePath(container: ByteArray): String? {
        val parser = parserFor(container)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "rootfile") {
                return parser.getAttributeValue(null, "full-path")
            }
        }
        return null
    }

    private class Creator(val id: String?, var name: String, var roles: Set<String>)

    private fun authorsIn(packageDocument: ByteArray): List<String> {
        val parser = parserFor(packageDocument)
        val creators = mutableListOf<Creator>()
        // EPUB 3 gives roles in separate elements that point back at the creator.
        val refinedRoles = mutableMapOf<String, MutableSet<String>>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when {
                parser.name == "creator" && parser.namespace == DUBLIN_CORE -> {
                    val id = parser.getAttributeValue(null, "id")
                    // EPUB 2 puts the role on the creator itself.
                    val role = parser.getAttributeValue(OPF, "role")
                    creators += Creator(id, parser.nextText().trim(), setOfNotNull(role))
                }

                parser.name == "meta" && parser.getAttributeValue(null, "property") == "role" -> {
                    val target = parser.getAttributeValue(null, "refines")?.removePrefix("#") ?: continue
                    refinedRoles.getOrPut(target) { mutableSetOf() } += parser.nextText().trim()
                }
            }
        }
        creators.forEach { creator -> creator.roles += refinedRoles[creator.id].orEmpty() }
        val named = creators.filter { it.name.isNotEmpty() }
        // Prefer those declared as authors; failing that, those with no declared role.
        return named.filter { AUTHOR in it.roles }
            .ifEmpty { named.filter { it.roles.isEmpty() } }
            .map { it.name }
    }

    // The platform parser does not load external entities, which matters for untrusted files.
    private fun parserFor(bytes: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        setInput(ByteArrayInputStream(bytes), null)
    }

    private companion object {
        const val DUBLIN_CORE = "http://purl.org/dc/elements/1.1/"
        const val OPF = "http://www.idpf.org/2007/opf"
        const val AUTHOR = "aut"
    }
}
