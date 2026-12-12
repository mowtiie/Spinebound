package com.mowtiie.spinebound.data.readium

import android.net.Uri
import com.mowtiie.spinebound.core.IoDispatcher
import com.mowtiie.spinebound.core.Traces
import com.mowtiie.spinebound.core.traced
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Manifest
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.data.Container
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.resource.Resource
import org.readium.r2.shared.util.resource.TransformingContainer
import org.readium.r2.shared.util.resource.map
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener

// files are the book's entries as they are stored, without the changes made to pages as they are read. They are
// open for as long as the publication is.
class OpenedEpub(val publication: Publication, val files: Container<Resource>)

class PublicationProvider @Inject constructor(
    private val assetRetriever: AssetRetriever,
    private val publicationOpener: PublicationOpener,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) {
    // Null when the file is not a readable EPUB. The caller must close what it gets.
    suspend fun openEpub(uri: String): Publication? = openForReading(uri)?.publication

    suspend fun openForReading(uri: String): OpenedEpub? {
        var opened: OpenedEpub? = null
        try {
            return withContext(dispatcher) { openSafely(uri).also { opened = it } }
        } catch (e: Throwable) {
            // withContext throws on return if the caller was cancelled, which would drop an open publication.
            opened?.publication?.close()
            throw e
        }
    }

    private suspend fun openSafely(uri: String): OpenedEpub? = try {
        open(uri)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Malformed books must never crash the app.
        null
    }

    private suspend fun open(uri: String): OpenedEpub? {
        val url = Uri.parse(uri).toAbsoluteUrl() ?: return null
        val asset = assetRetriever.retrieve(url).getOrElse { return null }
        var files: Container<Resource>? = null
        val publication = publicationOpener.open(
            asset,
            allowUserInteraction = false,
            // Readium (3.4.0) runs this twice for one opening; the second time must leave things as they are.
            onCreatePublication = {
                if (files == null) {
                    files = container
                    container = withPictureColors(manifest, container)
                }
            }
        ).getOrElse {
            asset.close()
            return null
        }
        if (!publication.conformsTo(Publication.Profile.EPUB)) {
            publication.close()
            return null
        }
        return OpenedEpub(publication, checkNotNull(files))
    }

    // Pages are altered as they are read; the book's file is never touched.
    private fun withPictureColors(manifest: Manifest, container: Container<Resource>): Container<Resource> =
        TransformingContainer(container) { url, resource ->
            if (manifest.linkWithHref(url)?.mediaType?.isHtml == true) {
                resource.map { page -> traced(Traces.PICTURE_COLORS) { Try.success(keepPictureColors(page)) } }
            } else {
                resource
            }
        }
}
