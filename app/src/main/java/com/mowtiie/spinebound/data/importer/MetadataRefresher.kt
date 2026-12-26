package com.mowtiie.spinebound.data.importer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookEditsDao
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.readium.PublicationMetadataReader
import com.mowtiie.spinebound.domain.model.ImportProgress
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

// Book details are read once, at import. When the way they are read improves, this reads the library again.
@Singleton
class MetadataRefresher @Inject constructor(
    private val bookDao: BookDao,
    private val editsDao: BookEditsDao,
    private val metadataReader: PublicationMetadataReader,
    private val coverStore: CoverStore,
    private val dataStore: DataStore<Preferences>,
    private val lock: LibraryLock,
    private val tracker: ImportTracker
) {
    private val restoring = Mutex()

    // Tried again each time, but no longer shown as progress, or a rescan would seem to be adding them.
    private val unreadable = mutableSetOf<Long>()

    suspend fun refreshOutdated() {
        if ((dataStore.data.first()[VERSION] ?: 0) >= CURRENT_VERSION) return
        for (book in bookDao.getAll()) {
            if (book.isRemoved) continue
            if (book.isMissing) {
                awaitCover(book.id)
                continue
            }
            val metadata = metadataReader.read(book.uri) ?: continue
            lock.withLock {
                val current = bookDao.getById(book.id) ?: return@withLock
                // A cover that already worked is kept.
                val cover = current.coverPath?.takeUnless { it == COVER_PENDING }
                    ?: metadata.cover?.let { coverStore.save(it) ?: current.coverPath }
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

    // Before imports marked their books, one that came without a cover was never given one.
    private suspend fun awaitCover(id: Long) = lock.withLock {
        val current = bookDao.getById(id) ?: return@withLock
        if (current.isMissing && current.coverPath == null) bookDao.setCoverPath(id, COVER_PENDING)
    }

    suspend fun hasWaitingCovers(): Boolean = bookDao.getAll().any {
        !it.isRemoved && !it.isMissing && it.id !in unreadable && coverStore.needsCover(it.coverPath)
    }

    // A library restored from a backup comes without its covers, which are not backed up, so they are read from
    // the books again once those can be opened. One run at a time, so that no book is read twice; progress is
    // reported from here, whoever asked. counted is the scan's progress, when the covers are to carry it on.
    suspend fun restoreCovers(counted: ImportProgress? = null) = restoring.withLock {
        dropLostCustomCovers()
        val waiting = bookDao.getAll()
            .filter { !it.isRemoved && !it.isMissing && coverStore.needsCover(it.coverPath) }
        if (waiting.isEmpty()) return@withLock
        val readers = Semaphore(COVERS_AT_ONCE)
        val shown = waiting.map { it.id }.toSet() - unreadable
        val before = counted?.done ?: 0
        var done = 0
        fun report() {
            if (shown.isNotEmpty()) {
                tracker.onCoverProgress(ImportProgress(before + done, before + shown.size))
            }
        }
        try {
            report()
            // Covers take over from here; the scan's count would otherwise stay in front of theirs.
            if (counted != null && shown.isNotEmpty()) tracker.onScanProgress(null)
            // In groups, so the library is redrawn once for each and not for every book.
            for (group in waiting.chunked(COVER_GROUP_SIZE)) {
                val read = coroutineScope {
                    group.map { book ->
                        async {
                            val metadata = readers.withPermit { metadataReader.read(book.uri) }
                            // Reads end on several threads.
                            synchronized(restoring) {
                                if (book.id in shown) done++
                                report()
                            }
                            book to metadata
                        }
                    }.awaitAll()
                }
                val written = writeCovers(read.mapNotNull { (book, metadata) -> metadata?.let { book to it.cover } })
                group.forEach { if (it.id in written) unreadable -= it.id else unreadable += it.id }
            }
        } finally {
            tracker.onCoverProgress(null)
        }
    }

    // Returns the books whose cover could be read and saved.
    private suspend fun writeCovers(covers: List<Pair<BookEntity, ByteArray?>>): Set<Long> = lock.withLock {
        val changes = covers.mapNotNull { (book, cover) -> coverStore.coverChange(book.id, book.coverPath, cover) }
        val made = bookDao.setCovers(changes)
        // Someone else gave these a cover while this one was read.
        (changes - made.toSet()).forEach { change -> change.coverPath?.let { coverStore.delete(it) } }
        changes.map { it.id }.toSet()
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
        private const val COVERS_AT_ONCE = 4
        private const val COVER_GROUP_SIZE = 8

        // 1: authors follow their declared roles, and undeclared covers are found.
        // 2: series, the place in it, and subjects are read.
        // 3: subtitle, ISBN, publication date, translators, editors and illustrators are read.
        // 4: covers missing from imported books are read.
        const val CURRENT_VERSION = 4
        const val KEY_VERSION = "metadata_version"
        private val VERSION = intPreferencesKey(KEY_VERSION)
    }
}
