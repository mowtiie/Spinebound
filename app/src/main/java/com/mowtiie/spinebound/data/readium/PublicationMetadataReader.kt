package com.mowtiie.spinebound.data.readium

import androidx.core.text.HtmlCompat
import com.mowtiie.spinebound.core.IoDispatcher
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Publication

class PublicationMetadata(
    val title: String?,
    val author: String?,
    val description: String?,
    val publisher: String?,
    val language: String?,
    // JPEG bytes, already scaled down.
    val cover: ByteArray?,
    val series: String? = null,
    // Where the book comes in its series, if it says.
    val seriesIndex: Double? = null,
    val subjects: List<String> = emptyList()
)

interface PublicationMetadataReader {
    // Null when the file is not a readable EPUB.
    suspend fun read(uri: String): PublicationMetadata?

    // The cover at up to the given size, for showing large. Null when there is none or the file cannot be read.
    suspend fun readCover(uri: String, maxWidth: Int, maxHeight: Int): ByteArray?
}

class ReadiumMetadataReader @Inject constructor(
    private val publicationProvider: PublicationProvider,
    private val coverExtractor: CoverExtractor,
    private val authorRoles: AuthorRoles,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : PublicationMetadataReader {
    override suspend fun read(uri: String): PublicationMetadata? = withContext(dispatcher) {
        val publication = publicationProvider.openEpub(uri) ?: return@withContext null
        try {
            publication.toMetadata()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Malformed books must never crash an import.
            null
        } finally {
            publication.close()
        }
    }

    override suspend fun readCover(uri: String, maxWidth: Int, maxHeight: Int): ByteArray? = withContext(dispatcher) {
        val publication = publicationProvider.openEpub(uri) ?: return@withContext null
        try {
            coverExtractor.extract(publication, maxWidth, maxHeight)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            publication.close()
        }
    }

    private suspend fun Publication.toMetadata() = PublicationMetadata(
        title = metadata.title.clean(),
        author = (authorRoles.authors(this) ?: metadata.authors.joinToString { it.name }).clean(),
        description = metadata.description?.let {
            HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
        }.clean(),
        publisher = metadata.publishers.joinToString { it.name }.clean(),
        language = metadata.languages.firstOrNull().clean(),
        cover = coverExtractor.extract(this),
        series = metadata.belongsToSeries.firstOrNull()?.name.clean(),
        seriesIndex = metadata.belongsToSeries.firstOrNull()?.position,
        subjects = metadata.subjects.mapNotNull { it.name.clean() }.distinct()
    )

    private fun String?.clean(): String? = this?.trim()?.ifEmpty { null }
}
