package com.mowtiie.spinebound.data.importer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookEditsDao
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import javax.inject.Inject
import kotlinx.coroutines.flow.first

// Book details are read once, at import. When the way they are read improves, this reads the library again.
class MetadataRefresher @Inject constructor(
    private val bookDao: BookDao,
    private val editsDao: BookEditsDao,
    private val metadataReader: PublicationMetadataReader,
    private val coverStore: CoverStore,
    private val dataStore: DataStore<Preferences>,
    private val lock: LibraryLock
) {
    suspend fun refreshOutdated() {
        if ((dataStore.data.first()[VERSION] ?: 0) >= CURRENT_VERSION) return
        for (book in bookDao.getAll()) {
            if (book.isRemoved || book.isMissing) continue
            val metadata = metadataReader.read(book.uri) ?: continue
            lock.withLock {
                val current = bookDao.getById(book.id) ?: return@withLock
                // A cover that already worked is kept.
                val cover = current.coverPath ?: metadata.cover?.let { coverStore.save(it) }
                bookDao.updateMetadata(
                    current.id,
                    metadata.author,
                    cover,
                    metadata.series,
                    metadata.seriesIndex,
                    metadata.subjects.ifEmpty { null },
                    metadata.subtitle,
                    metadata.isbn,
                    metadata.publishedAt,
                    metadata.translator,
                    metadata.editor,
                    metadata.illustrator
                )
            }
        }
        // Set last, so an interrupted refresh runs again.
        dataStore.edit { it[VERSION] = CURRENT_VERSION }
    }

    // A library restored from a backup comes without its covers, which are not backed up, so they are read from
    // the books again once those can be opened.
    suspend fun restoreCovers() {
        dropLostCustomCovers()
        for (book in bookDao.getAll()) {
            val path = book.coverPath ?: continue
            if (book.isRemoved || book.isMissing || coverStore.exists(path)) continue
            val metadata = metadataReader.read(book.uri) ?: continue
            val cover = metadata.cover ?: continue
            lock.withLock {
                val current = bookDao.getById(book.id) ?: return@withLock
                // If it cannot be written, the old path stays so that the next scan tries again.
                val saved = coverStore.save(cover) ?: return@withLock
                bookDao.updateMetadata(
                    current.id,
                    current.author,
                    saved,
                    current.series,
                    current.seriesIndex,
                    current.subjects,
                    current.subtitle,
                    current.isbn,
                    current.publishedAt,
                    current.translator,
                    current.editor,
                    current.illustrator
                )
            }
        }
    }

    // A picture the reader chose is not backed up, so after a restore the book shows its own cover again.
    private suspend fun dropLostCustomCovers() {
        for (edits in editsDao.getAll()) {
            val path = edits.coverPath ?: continue
            if (coverStore.exists(path)) continue
            lock.withLock {
                val current = editsDao.getByBookId(edits.bookId)?.takeIf { it.coverPath == path } ?: return@withLock
                val kept = current.copy(coverPath = null)
                if (kept == BookEditsEntity(kept.bookId)) editsDao.delete(kept.bookId) else editsDao.upsert(kept)
            }
        }
    }

    companion object {
        // 1: authors follow their declared roles, and undeclared covers are found.
        // 2: series, the place in it, and subjects are read.
        // 3: subtitle, ISBN, publication date, translators, editors and illustrators are read.
        const val CURRENT_VERSION = 3
        const val KEY_VERSION = "metadata_version"
        private val VERSION = intPreferencesKey(KEY_VERSION)
    }
}
