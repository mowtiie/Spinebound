package com.mowtiie.spinebound.data.readium

import android.net.Uri
import androidx.core.text.HtmlCompat
import com.mowtiie.spinebound.core.IoDispatcher
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener

class PublicationMetadata(
    val title: String?,
    val author: String?,
    val description: String?,
    val publisher: String?,
    val language: String?,
    // JPEG bytes, already scaled down.
    val cover: ByteArray?
)

interface PublicationMetadataReader {
    // Null when the file is not a readable EPUB.
    suspend fun read(uri: String): PublicationMetadata?
}

class ReadiumMetadataReader @Inject constructor(
    private val assetRetriever: AssetRetriever,
    private val publicationOpener: PublicationOpener,
    private val coverExtractor: CoverExtractor,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : PublicationMetadataReader {
    override suspend fun read(uri: String): PublicationMetadata? = withContext(dispatcher) {
        try {
            open(uri)?.let { publication ->
                try {
                    publication.toMetadata()
                } finally {
                    publication.close()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Malformed books must never crash an import.
            null
        }
    }

    private suspend fun open(uri: String): Publication? {
        val url = Uri.parse(uri).toAbsoluteUrl() ?: return null
        val asset = assetRetriever.retrieve(url).getOrElse { return null }
        val publication = publicationOpener.open(asset, allowUserInteraction = false).getOrElse {
            asset.close()
            return null
        }
        if (!publication.conformsTo(Publication.Profile.EPUB)) {
            publication.close()
            return null
        }
        return publication
    }

    private suspend fun Publication.toMetadata() = PublicationMetadata(
        title = metadata.title.clean(),
        author = metadata.authors.joinToString { it.name }.clean(),
        description = metadata.description?.let {
            HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
        }.clean(),
        publisher = metadata.publishers.joinToString { it.name }.clean(),
        language = metadata.languages.firstOrNull().clean(),
        cover = coverExtractor.extract(this)
    )

    private fun String?.clean(): String? = this?.trim()?.ifEmpty { null }
}
