package com.mowtiie.spinebound.data.readium

import android.net.Uri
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

class PublicationProvider @Inject constructor(
    private val assetRetriever: AssetRetriever,
    private val publicationOpener: PublicationOpener,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) {
    // Null when the file is not a readable EPUB. The caller must close what it gets.
    suspend fun openEpub(uri: String): Publication? {
        var opened: Publication? = null
        try {
            return withContext(dispatcher) { openSafely(uri).also { opened = it } }
        } catch (e: Throwable) {
            // withContext throws on return if the caller was cancelled, which would drop an open publication.
            opened?.close()
            throw e
        }
    }

    private suspend fun openSafely(uri: String): Publication? = try {
        open(uri)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Malformed books must never crash the app.
        null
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
}
