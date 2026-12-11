package com.mowtiie.spinebound.data.backup

import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.data.db.Converters
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookmarkDao
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import com.mowtiie.spinebound.data.importer.BookIndex
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SpacingPreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.ThemeMode
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

interface BackupRepository {
    // Writes settings, books, places and bookmarks to a document the user chose.
    suspend fun export(uri: String): BackupOutcome

    // Merges a backup into the library and takes its settings.
    suspend fun import(uri: String): BackupOutcome
}

class DefaultBackupRepository @Inject constructor(
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao,
    private val appPreferences: AppPreferencesRepository,
    private val readerPreferences: ReaderPreferencesRepository,
    private val documentSource: DocumentSource,
    private val files: BackupFiles,
    private val clock: Clock,
    private val lock: LibraryLock
) : BackupRepository {
    private val converters = Converters()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        // Empty values need not be written.
        explicitNulls = false
    }

    override suspend fun export(uri: String): BackupOutcome {
        val backup = LibraryBackup(
            format = LibraryBackup.FORMAT,
            version = LibraryBackup.VERSION,
            exportedAt = clock.now(),
            app = appPreferences.settings.first().toBackup(),
            reader = readerPreferences.settings.first().toBackup(),
            books = lock.withLock {
                val bookmarks = bookmarkDao.getAll().groupBy { it.bookId }
                // Removed books are on their way out, waiting only for Undo to run out.
                bookDao.getAll().filterNot { it.isRemoved }.map { it.toBackup(bookmarks[it.id].orEmpty()) }
            }
        )
        return if (files.write(uri, json.encodeToString(backup))) BackupOutcome.Exported else BackupOutcome.Failed
    }

    override suspend fun import(uri: String): BackupOutcome {
        val text = files.read(uri) ?: return BackupOutcome.Failed
        val backup = try {
            json.decodeFromString<LibraryBackup>(text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        if (backup == null || backup.format != LibraryBackup.FORMAT || backup.version > LibraryBackup.VERSION) {
            return BackupOutcome.NotABackup
        }
        var books = 0
        var bookmarks = 0
        lock.withLock {
            // Matched the way the importer matches files, so a book found again later relinks the same way.
            val index = BookIndex(bookDao.getAll().filterNot { it.isRemoved }, documentSource)
            val known = bookmarkDao.getAll().groupBy({ it.bookId }, { it.locatorJson to it.createdAt })
            for (book in backup.books) {
                val match = (
                    index.findByKey(documentSource.documentKey(book.uri))
                        ?: index.findBySignature(book.fileSize, book.title, book.author)
                    )?.book
                val bookId = if (match != null) {
                    merge(match, book)
                    match.id
                } else {
                    // Its file is not known here yet. Missing until it is added again, which relinks it.
                    val entity = book.toEntity()
                    val id = bookDao.insert(entity)
                    if (id <= 0) continue
                    index.add(entity.copy(id = id), isPending = false)
                    id
                }
                books++
                val existing = known[bookId].orEmpty().toSet()
                val added = book.bookmarks
                    .filter {
                        (it.locator to it.createdAt) !in existing && converters.jsonToLocator(it.locator) != null
                    }
                    .map { it.toEntity(bookId) }
                bookmarkDao.insertAll(added)
                bookmarks += added.size
            }
        }
        backup.app.applyTo(appPreferences)
        backup.reader.applyTo(readerPreferences)
        return BackupOutcome.Imported(books, bookmarks)
    }

    // The newer place wins, and a book finished in either copy stays finished.
    private suspend fun merge(current: BookEntity, backup: BookBackup) {
        val openedAt = backup.lastOpenedAt
        if (openedAt != null && openedAt > (current.lastOpenedAt ?: Long.MIN_VALUE)) {
            bookDao.updatePosition(current.id, converters.jsonToLocator(backup.locator), backup.progression, openedAt)
        }
        if (backup.isFinished && !current.isFinished) bookDao.setFinished(listOf(current.id), true)
    }

    private fun BookEntity.toBackup(bookmarks: List<BookmarkEntity>) = BookBackup(
        uri = uri,
        title = title,
        author = author,
        description = description,
        publisher = publisher,
        language = language,
        fileSize = fileSize,
        addedAt = addedAt,
        lastOpenedAt = lastOpenedAt,
        progression = progression,
        locator = converters.locatorToJson(locator),
        isFinished = isFinished,
        bookmarks = bookmarks.map {
            BookmarkBackup(it.locatorJson, it.chapterTitle, it.snippet, it.progression, it.createdAt, it.note)
        }
    )

    private fun BookBackup.toEntity() = BookEntity(
        uri = uri,
        title = title,
        author = author,
        description = description,
        publisher = publisher,
        language = language,
        fileSize = fileSize,
        addedAt = addedAt,
        lastOpenedAt = lastOpenedAt,
        progression = progression.coerceIn(0f, 1f),
        locator = converters.jsonToLocator(locator),
        isFinished = isFinished,
        isMissing = true
    )

    private fun BookmarkBackup.toEntity(bookId: Long) = BookmarkEntity(
        bookId = bookId,
        locatorJson = locator,
        chapterTitle = chapterTitle,
        snippet = snippet,
        progression = progression.coerceIn(0f, 1f),
        createdAt = createdAt,
        note = note
    )
}

private fun AppSettings.toBackup() = AppSettingsBackup(
    themeMode = themeMode.name,
    dynamicColor = dynamicColor,
    contrastLevel = contrastLevel.name,
    librarySort = librarySort.name,
    libraryLayout = libraryLayout.name,
    libraryFilters = libraryFilters.map { it.name },
    keepScreenOn = keepScreenOn,
    volumeKeysTurnPages = volumeKeysTurnPages,
    tapZonesEnabled = tapZonesEnabled,
    missingBooksBehavior = missingBooksBehavior.name
)

private fun ReaderSettings.toBackup() = ReaderSettingsBackup(
    theme = theme.name,
    fontSize = fontSize,
    font = font.name,
    lineSpacing = lineSpacing.name,
    pageMargins = pageMargins.name,
    textAlignment = textAlignment.name,
    readingMode = readingMode.name,
    publisherStyles = publisherStyles
)

// Only what the file has and this version understands is changed.
private suspend fun AppSettingsBackup.applyTo(preferences: AppPreferencesRepository) {
    enumOrNull<ThemeMode>(themeMode)?.let { preferences.setThemeMode(it) }
    dynamicColor?.let { preferences.setDynamicColor(it) }
    enumOrNull<ContrastLevel>(contrastLevel)?.let { preferences.setContrastLevel(it) }
    enumOrNull<BookSort>(librarySort)?.let { preferences.setLibrarySort(it) }
    enumOrNull<LibraryLayout>(libraryLayout)?.let { preferences.setLibraryLayout(it) }
    libraryFilters?.let { names ->
        preferences.setLibraryFilters(names.mapNotNull { enumOrNull<BookStatus>(it) }.toSet())
    }
    keepScreenOn?.let { preferences.setKeepScreenOn(it) }
    volumeKeysTurnPages?.let { preferences.setVolumeKeysTurnPages(it) }
    tapZonesEnabled?.let { preferences.setTapZonesEnabled(it) }
    enumOrNull<MissingBooksBehavior>(missingBooksBehavior)?.let { preferences.setMissingBooksBehavior(it) }
}

private suspend fun ReaderSettingsBackup.applyTo(preferences: ReaderPreferencesRepository) {
    enumOrNull<ReaderTheme>(theme)?.let { preferences.setTheme(it) }
    fontSize?.let { preferences.setFontSize(it) }
    enumOrNull<ReaderFont>(font)?.let { preferences.setFont(it) }
    enumOrNull<SpacingPreset>(lineSpacing)?.let { preferences.setLineSpacing(it) }
    enumOrNull<SpacingPreset>(pageMargins)?.let { preferences.setPageMargins(it) }
    enumOrNull<TextAlignment>(textAlignment)?.let { preferences.setTextAlignment(it) }
    enumOrNull<ReadingMode>(readingMode)?.let { preferences.setReadingMode(it) }
    publisherStyles?.let { preferences.setPublisherStyles(it) }
}

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }
