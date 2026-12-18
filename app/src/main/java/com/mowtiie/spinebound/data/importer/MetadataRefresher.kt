package com.mowtiie.spinebound.data.importer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import javax.inject.Inject
import kotlinx.coroutines.flow.first

// Book details are read once, at import. When the way they are read improves, this reads the library again.
class MetadataRefresher @Inject constructor(
    private val bookDao: BookDao,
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
                    metadata.subjects.ifEmpty { null }
                )
            }
        }
        // Set last, so an interrupted refresh runs again.
        dataStore.edit { it[VERSION] = CURRENT_VERSION }
    }

    // A library restored from a backup comes without its covers, which are not backed up, so they are read from
    // the books again once those can be opened.
    suspend fun restoreCovers() {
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
                    current.subjects
                )
            }
        }
    }

    companion object {
        // 1: authors follow their declared roles, and undeclared covers are found.
        // 2: series, the place in it, and subjects are read.
        const val CURRENT_VERSION = 2
        const val KEY_VERSION = "metadata_version"
        private val VERSION = intPreferencesKey(KEY_VERSION)
    }
}
