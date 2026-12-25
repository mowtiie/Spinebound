package com.mowtiie.spinebound.data.backup

import androidx.room.withTransaction
import com.mowtiie.spinebound.core.Clock
import com.mowtiie.spinebound.core.IoDispatcher
import com.mowtiie.spinebound.data.db.AppDatabase
import com.mowtiie.spinebound.data.db.Converters
import com.mowtiie.spinebound.data.db.dao.BookDao
import com.mowtiie.spinebound.data.db.dao.BookEditsDao
import com.mowtiie.spinebound.data.db.dao.BookmarkDao
import com.mowtiie.spinebound.data.db.dao.HighlightDao
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import com.mowtiie.spinebound.data.db.entity.HighlightEntity
import com.mowtiie.spinebound.data.importer.BookIndex
import com.mowtiie.spinebound.data.importer.COVER_PENDING
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.LibraryLock
import com.mowtiie.spinebound.data.preferences.AppPreferencesRepository
import com.mowtiie.spinebound.data.preferences.BackupPreferencesRepository
import com.mowtiie.spinebound.data.preferences.ReaderPreferencesRepository
import com.mowtiie.spinebound.data.preferences.toLook
import com.mowtiie.spinebound.data.preferences.toStored
import com.mowtiie.spinebound.domain.model.AppSettings
import com.mowtiie.spinebound.domain.model.AutoBackupSettings
import com.mowtiie.spinebound.domain.model.BACKUPS_KEPT_OPTIONS
import com.mowtiie.spinebound.domain.model.BackupFrequency
import com.mowtiie.spinebound.domain.model.BackupOutcome
import com.mowtiie.spinebound.domain.model.BookSort
import com.mowtiie.spinebound.domain.model.BookStatus
import com.mowtiie.spinebound.domain.model.ContentsTab
import com.mowtiie.spinebound.domain.model.ContrastLevel
import com.mowtiie.spinebound.domain.model.GroupField
import com.mowtiie.spinebound.domain.model.GroupLevel
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.HistorySort
import com.mowtiie.spinebound.domain.model.LibraryLayout
import com.mowtiie.spinebound.domain.model.MAX_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MAX_RATING
import com.mowtiie.spinebound.domain.model.MIN_FONT_SIZE
import com.mowtiie.spinebound.domain.model.MIN_RATING
import com.mowtiie.spinebound.domain.model.MissingBooksBehavior
import com.mowtiie.spinebound.domain.model.ProgressStyle
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SortDirection
import com.mowtiie.spinebound.domain.model.StatusItem
import com.mowtiie.spinebound.domain.model.TapZonePreset
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.domain.model.lineSpacingNamed
import com.mowtiie.spinebound.domain.model.readerActionOf
import com.mowtiie.spinebound.domain.model.sideMarginNamed
import com.mowtiie.spinebound.domain.model.statusHoldOf
import com.mowtiie.spinebound.domain.model.tapZonesOf
import com.mowtiie.spinebound.domain.model.toolbarOf
import com.mowtiie.spinebound.domain.model.withLook
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// hash is the same for the same content, whenever it was taken.
data class BackupSnapshot(val text: String, val hash: String, val isEmpty: Boolean)

interface BackupRepository {
    // Writes settings, books, places and bookmarks to a document the user chose.
    suspend fun export(uri: String): BackupOutcome

    // What an export would write now.
    suspend fun snapshot(): BackupSnapshot

    // Merges a backup into the library and, if asked, takes its settings.
    suspend fun import(uri: String, restoreSettings: Boolean): BackupOutcome
}

class DefaultBackupRepository @Inject constructor(
    private val database: AppDatabase,
    private val bookDao: BookDao,
    private val editsDao: BookEditsDao,
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao,
    private val appPreferences: AppPreferencesRepository,
    private val readerPreferences: ReaderPreferencesRepository,
    private val backupPreferences: BackupPreferencesRepository,
    private val scheduler: AutoBackupScheduler,
    private val documentSource: DocumentSource,
    private val files: BackupFiles,
    private val clock: Clock,
    private val lock: LibraryLock,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BackupRepository {
    private val converters = Converters()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        // Empty values need not be written.
        explicitNulls = false
    }

    override suspend fun export(uri: String): BackupOutcome = withContext(dispatcher) {
        if (files.write(uri, snapshot().text)) BackupOutcome.Exported else BackupOutcome.Failed
    }

    override suspend fun snapshot(): BackupSnapshot = withContext(dispatcher) {
        val backup = LibraryBackup(
            format = LibraryBackup.FORMAT,
            version = LibraryBackup.VERSION,
            exportedAt = clock.now(),
            app = appPreferences.settings.first().toBackup(),
            reader = readerPreferences.settings.first().toBackup(),
            autoBackup = backupPreferences.settings.first().toChoices(),
            books = lock.withLock {
                val bookmarks = bookmarkDao.getAll().groupBy { it.bookId }
                val highlights = highlightDao.getAll().groupBy { it.bookId }
                val edits = editsDao.getAll().associateBy { it.bookId }
                // Removed books are on their way out, waiting only for Undo to run out.
                bookDao.getAll().filterNot {
                    it.isRemoved
                }.map { it.toBackup(bookmarks[it.id].orEmpty(), highlights[it.id].orEmpty(), edits[it.id]) }
            }
        )
        BackupSnapshot(
            text = json.encodeToString(backup),
            hash = sha256(json.encodeToString(backup.copy(exportedAt = 0))),
            isEmpty = backup.books.isEmpty()
        )
    }

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray())
        .joinToString("") { "%02x".format(it) }

    // Not cancelled by leaving the screen: half a library merged and no settings would be worse than waiting.
    override suspend fun import(uri: String, restoreSettings: Boolean): BackupOutcome =
        withContext(dispatcher + NonCancellable) { read(uri, restoreSettings) }

    private suspend fun read(uri: String, restoreSettings: Boolean): BackupOutcome {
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
        val merged = lock.withLock {
            // One transaction, so the library is redrawn once and not for every book.
            database.withTransaction { merge(backup.books) }
        }
        if (restoreSettings) {
            backup.app.applyTo(appPreferences)
            backup.reader.applyTo(readerPreferences)
            backup.autoBackup?.let { restore(it) }
        }
        return merged
    }

    private suspend fun restore(choices: AutoBackupChoices) {
        enumOrNull<BackupFrequency>(choices.frequency)?.let { backupPreferences.setFrequency(it) }
        choices.kept?.takeIf { it in BACKUPS_KEPT_OPTIONS }?.let { backupPreferences.setBackupsKept(it) }
        val folder = backupPreferences.settings.first().folderUri
        when (choices.enabled) {
            // Turned on only where there is a folder to write to.
            true -> if (folder != null && documentSource.isWritable(folder)) backupPreferences.setEnabled(true)

            false -> backupPreferences.setEnabled(false)

            null -> Unit
        }
        val restored = backupPreferences.settings.first()
        if (restored.isEnabled) scheduler.schedule(restored.frequency, runNow = false) else scheduler.cancel()
    }

    private suspend fun merge(backupBooks: List<BookBackup>): BackupOutcome.Imported {
        var books = 0
        val ids = mutableSetOf<Long>()
        var bookmarks = 0
        // Matched the way the importer matches files, so a book found again later relinks the same way. Removed
        // books are included, so that one waiting for Undo is not added again beside itself.
        val index = BookIndex(bookDao.getAll(), documentSource)
        // Kept up to date, so a book listed twice in one file does not get its bookmarks twice.
        val known = bookmarkDao.getAll()
            .groupBy({ it.bookId }, { it.locatorJson to it.createdAt })
            .mapValues { it.value.toMutableSet() }
            .toMutableMap()
        // The same, for highlights: a passage already marked is not marked twice.
        val knownHighlights = highlightDao.getAll()
            .groupBy({ it.bookId }, { it.locatorJson })
            .mapValues { it.value.toMutableSet() }
            .toMutableMap()
        for (book in backupBooks) {
            val match = (
                index.findByKey(documentSource.documentKey(book.uri))
                    ?: index.findBySignature(book.fileSize, book.title, book.author)
                )?.book
            // The reader removed it here, which an import does not undo.
            if (match?.isRemoved == true) continue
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
            ids += bookId
            // Edits made here are not replaced.
            if (book.edits != null && editsDao.getByBookId(bookId) == null) {
                editsDao.upsert(book.edits.toEntity(bookId))
            }
            val existing = known.getOrPut(bookId) { mutableSetOf() }
            val added = book.bookmarks
                .filter { converters.jsonToLocator(it.locator) != null && existing.add(it.locator to it.createdAt) }
                .map { it.toEntity(bookId) }
            bookmarkDao.insertAll(added)
            bookmarks += added.size
            val knownForBook = knownHighlights.getOrPut(bookId) { mutableSetOf() }
            highlightDao.insertAll(
                book.highlights
                    .filter { converters.jsonToLocator(it.locator) != null && knownForBook.add(it.locator) }
                    .map { it.toEntity(bookId) }
            )
        }
        return BackupOutcome.Imported(books, bookmarks, ids)
    }

    // The newer place wins, and a book finished in either copy stays finished.
    private suspend fun merge(current: BookEntity, backup: BookBackup) {
        val openedAt = backup.lastOpenedAt
        // A newer date without a place it can go to would only lose the place already here.
        val locator = converters.jsonToLocator(backup.locator)
        if (openedAt != null && locator != null && openedAt > (current.lastOpenedAt ?: Long.MIN_VALUE)) {
            bookDao.updatePosition(current.id, locator, backup.progression.asProgression(), openedAt)
        }
        if (backup.isFinished && !current.isFinished) bookDao.setFinished(listOf(current.id), true)
        // Kept as a favorite in either copy; a rating already given here is not replaced.
        if (backup.isFavorite && !current.isFavorite) bookDao.setFavorite(listOf(current.id), true)
        val rating = backup.rating.asRating()
        if (rating != null && current.rating == null) bookDao.setRating(listOf(current.id), rating)
    }

    private fun BookEntity.toBackup(
        bookmarks: List<BookmarkEntity>,
        highlights: List<HighlightEntity>,
        edits: BookEditsEntity?
    ) = BookBackup(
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
        isFavorite = isFavorite,
        rating = rating,
        series = series,
        seriesIndex = seriesIndex,
        subjects = subjects.orEmpty(),
        subtitle = subtitle,
        isbn = isbn,
        publishedAt = publishedAt,
        translator = translator,
        editor = editor,
        illustrator = illustrator,
        edits = edits?.toBackup(),
        bookmarks = bookmarks.map {
            BookmarkBackup(it.locatorJson, it.chapterTitle, it.snippet, it.progression, it.createdAt, it.note)
        },
        highlights = highlights.map {
            HighlightBackup(it.locatorJson, it.text, it.color, it.note, it.progression, it.createdAt, it.style)
        }
    )

    private fun BookBackup.toEntity() = BookEntity(
        coverPath = COVER_PENDING,
        uri = uri,
        title = title,
        author = author,
        description = description,
        publisher = publisher,
        language = language,
        fileSize = fileSize,
        addedAt = addedAt,
        lastOpenedAt = lastOpenedAt,
        progression = progression.asProgression(),
        locator = converters.jsonToLocator(locator),
        isFinished = isFinished,
        isMissing = true,
        isFavorite = isFavorite,
        rating = rating.asRating(),
        series = series,
        seriesIndex = seriesIndex?.takeIf { it.isFinite() },
        subjects = subjects.ifEmpty { null },
        subtitle = subtitle,
        isbn = isbn,
        publishedAt = publishedAt,
        translator = translator,
        editor = editor,
        illustrator = illustrator
    )

    private fun BookEditsEntity.toBackup() = BookEditsBackup(
        title, subtitle, author, translator, editor, illustrator, description, publisher, language, isbn,
        publishedAt, series, seriesIndex, subjects
    )

    private fun BookEditsBackup.toEntity(bookId: Long) = BookEditsEntity(
        bookId = bookId,
        title = title,
        subtitle = subtitle,
        author = author,
        translator = translator,
        editor = editor,
        illustrator = illustrator,
        description = description,
        publisher = publisher,
        language = language,
        isbn = isbn,
        publishedAt = publishedAt,
        series = series,
        seriesIndex = seriesIndex?.takeIf { it.isFinite() },
        subjects = subjects
    )

    private fun HighlightBackup.toEntity(bookId: Long) = HighlightEntity(
        bookId = bookId,
        locatorJson = locator,
        text = text,
        // A color this version does not know is not a reason to refuse the highlight.
        color = HighlightColor.entries.firstOrNull { it.name == color }?.name ?: HighlightColor.YELLOW.name,
        style = HighlightStyle.entries.firstOrNull { it.name == style }?.name ?: HighlightStyle.HIGHLIGHT.name,
        note = note,
        progression = progression.asProgression(),
        createdAt = createdAt
    )

    private fun BookmarkBackup.toEntity(bookId: Long) = BookmarkEntity(
        bookId = bookId,
        locatorJson = locator,
        chapterTitle = chapterTitle,
        snippet = snippet,
        progression = progression.asProgression(),
        createdAt = createdAt,
        note = note
    )
}

private fun AppSettings.toBackup() = AppSettingsBackup(
    themeMode = themeMode.name,
    dynamicColor = dynamicColor,
    contrastLevel = contrastLevel.name,
    librarySort = librarySort.name,
    librarySortDirection = librarySortDirection.name,
    historySort = historySort.name,
    historySortDirection = historySortDirection.name,
    libraryLayout = libraryLayout.name,
    libraryFilters = libraryFilters.map { it.name },
    continueReadingCarousel = continueReadingCarousel,
    keepScreenOn = keepScreenOn,
    // The two switches are still written, for a version from before there were actions.
    volumeKeysTurnPages = volumeUpAction == ReaderAction.PREVIOUS_PAGE && volumeDownAction == ReaderAction.NEXT_PAGE,
    tapZonesEnabled = tapZones != TapZonePreset.OFF.zones,
    tapZones = tapZones.map { it.name },
    swipeUp = swipeUpAction.name,
    swipeDown = swipeDownAction.name,
    volumeUp = volumeUpAction.name,
    volumeDown = volumeDownAction.name,
    statusHold = statusHoldActions.map { it.name },
    autoScrollSpeed = autoScrollSpeed,
    toolbarItems = toolbarItems.map { it.name },
    reversedContentsTabs = reversedContentsTabs.map { it.name },
    missingBooksBehavior = missingBooksBehavior.name,
    favoritesOnly = libraryFavoritesOnly,
    groupField = libraryGroup?.field?.name ?: AppSettingsBackup.NO_GROUPING,
    groupValue = libraryGroup?.value,
    railExpanded = isRailExpanded,
    progressStyle = progressStyle.name,
    progressOnlyReading = progressOnlyReading,
    readAloudSpeed = readAloudSpeed,
    readAloudPitch = readAloudPitch,
    readAloudVoices = readAloudVoices
)

private fun AutoBackupSettings.toChoices() = AutoBackupChoices(isEnabled, frequency.name, backupsKept)

private fun ReaderSettings.toBackup() = ReaderSettingsBackup(
    theme = theme.name,
    fontSize = fontSize,
    font = font.name,
    lineHeight = lineSpacing,
    letterSpacing = letterSpacing,
    paragraphSpacing = paragraphSpacing,
    paragraphIndent = paragraphIndent,
    fontWeight = fontWeight,
    sideMargin = sideMargin,
    verticalMargin = verticalMargin,
    hyphenation = hyphenation,
    textColor = textColor,
    pageColor = pageColor,
    savedLooks = savedLooks.map { it.toStored() },
    statusBar = statusBar,
    statusItems = statusItems.map { it.name },
    brightnessSwipe = brightnessSwipe,
    warmth = warmth,
    textAlignment = textAlignment.name,
    readingMode = readingMode.name,
    publisherStyles = publisherStyles,
    highlightColor = highlightColor.name,
    highlightStyle = highlightStyle.name
)

// A damaged or edited file must not put an impossible value in the database.
// Anything outside 1 to 5 is no rating.
private fun Int?.asRating(): Int? = this?.takeIf { it >= MIN_RATING }?.coerceAtMost(MAX_RATING)

private fun Float.asProgression(): Float = if (isFinite()) coerceIn(0f, 1f) else 0f

// Only what the file has and this version understands is changed.
private suspend fun AppSettingsBackup.applyTo(preferences: AppPreferencesRepository) {
    enumOrNull<ThemeMode>(themeMode)?.let { preferences.setThemeMode(it) }
    dynamicColor?.let { preferences.setDynamicColor(it) }
    enumOrNull<ContrastLevel>(contrastLevel)?.let { preferences.setContrastLevel(it) }
    enumOrNull<BookSort>(librarySort)?.let { preferences.setLibrarySort(it) }
    // After the field, which puts its usual direction back when it changes.
    enumOrNull<SortDirection>(librarySortDirection)?.let { preferences.setLibrarySortDirection(it) }
    enumOrNull<HistorySort>(historySort)?.let { preferences.setHistorySort(it) }
    enumOrNull<SortDirection>(historySortDirection)?.let { preferences.setHistorySortDirection(it) }
    enumOrNull<LibraryLayout>(libraryLayout)?.let { preferences.setLibraryLayout(it) }
    continueReadingCarousel?.let { preferences.setContinueReadingCarousel(it) }
    libraryFilters?.let { names ->
        preferences.setLibraryFilters(names.mapNotNull { enumOrNull<BookStatus>(it) }.toSet())
    }
    favoritesOnly?.let { preferences.setLibraryFavoritesOnly(it) }
    enumOrNull<GroupField>(groupField)?.let { preferences.setLibraryGroup(GroupLevel(it, groupValue)) }
    if (groupField == AppSettingsBackup.NO_GROUPING) preferences.setLibraryGroup(null)
    enumOrNull<MissingBooksBehavior>(missingBooksBehavior)?.let { preferences.setMissingBooksBehavior(it) }
    railExpanded?.let { preferences.setRailExpanded(it) }
    enumOrNull<ProgressStyle>(progressStyle)?.let { preferences.setProgressStyle(it) }
    progressOnlyReading?.let { preferences.setProgressOnlyReading(it) }
    readAloudSpeed?.takeIf { it.isFinite() }?.let { preferences.setReadAloudSpeed(it) }
    readAloudPitch?.takeIf { it.isFinite() }?.let { preferences.setReadAloudPitch(it) }
    readAloudVoices?.forEach { (language, voice) -> preferences.setReadAloudVoice(language, voice) }
    keepScreenOn?.let { preferences.setKeepScreenOn(it) }
    // A file from before 1.3 has only the switches.
    val zones = tapZones?.let(::tapZonesOf)
        ?: tapZonesEnabled?.let { if (it) TapZonePreset.THIRDS.zones else TapZonePreset.OFF.zones }
    zones?.let { preferences.setTapZones(it) }
    readerActionOf(swipeUp)?.let { preferences.setSwipeAction(up = true, it) }
    readerActionOf(swipeDown)?.let { preferences.setSwipeAction(up = false, it) }
    val isTurning = volumeKeysTurnPages
    val up = readerActionOf(volumeUp)
        ?: isTurning?.let { if (it) ReaderAction.PREVIOUS_PAGE else ReaderAction.NOTHING }
    val down = readerActionOf(volumeDown)
        ?: isTurning?.let { if (it) ReaderAction.NEXT_PAGE else ReaderAction.NOTHING }
    up?.let { preferences.setVolumeAction(down = false, it) }
    down?.let { preferences.setVolumeAction(down = true, it) }
    autoScrollSpeed?.let { preferences.setAutoScrollSpeed(it) }
    toolbarItems?.let(::toolbarOf)?.let { restored -> preferences.updateToolbarItems { restored } }
    reversedContentsTabs?.let { names ->
        val restored = ContentsTab.entries.filter { it.name in names }.toSet()
        preferences.updateReversedContentsTabs { restored }
    }
    statusHold?.let(::statusHoldOf)?.forEachIndexed { index, action -> preferences.setStatusHoldAction(index, action) }
}

private suspend fun ReaderSettingsBackup.applyTo(preferences: ReaderPreferencesRepository) {
    // Looks are added to the ones here, taking the place of any of the same name. Before the theme, which
    // setting the colors would otherwise change.
    val looks = savedLooks.orEmpty().mapNotNull { it.toLook() }
    if (looks.isNotEmpty()) {
        val here = preferences.settings.first().savedLooks
        preferences.setSavedLooks(looks.fold(here) { all, look -> all.withLook(look) })
    }
    val themeHere = preferences.settings.first().theme
    if (textColor != null && pageColor != null) preferences.setColors(textColor, pageColor)
    preferences.setTheme(enumOrNull<ReaderTheme>(theme) ?: themeHere)
    // The brightness stays as it is on this device.
    statusBar?.let { preferences.setStatusBar(it) }
    statusItems?.let { names -> preferences.setStatusItems(names.mapNotNull { enumOrNull<StatusItem>(it) }.toSet()) }
    brightnessSwipe?.let { preferences.setBrightnessSwipe(it) }
    warmth?.takeIf { it.isFinite() }?.let { preferences.setWarmth(it) }
    fontSize?.takeIf { it.isFinite() }?.let { preferences.setFontSize(it.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)) }
    enumOrNull<ReaderFont>(font)?.let { preferences.setFont(it) }
    val numbers = mapOf(
        ReaderValue.LINE_SPACING to (lineHeight ?: lineSpacingNamed(lineSpacing)),
        ReaderValue.LETTER_SPACING to letterSpacing,
        ReaderValue.PARAGRAPH_SPACING to paragraphSpacing,
        ReaderValue.PARAGRAPH_INDENT to paragraphIndent,
        ReaderValue.FONT_WEIGHT to fontWeight,
        ReaderValue.SIDE_MARGIN to (sideMargin ?: sideMarginNamed(pageMargins)),
        ReaderValue.VERTICAL_MARGIN to verticalMargin
    )
    // The repository puts each on its own steps, which keeps it in range.
    numbers.forEach { (value, number) ->
        number?.takeIf { it.isFinite() }?.let { preferences.setValue(value, it) }
    }
    hyphenation?.let { preferences.setHyphenation(it) }
    enumOrNull<TextAlignment>(textAlignment)?.let { preferences.setTextAlignment(it) }
    enumOrNull<ReadingMode>(readingMode)?.let { preferences.setReadingMode(it) }
    publisherStyles?.let { preferences.setPublisherStyles(it) }
    enumOrNull<HighlightColor>(highlightColor)?.let { preferences.setHighlightColor(it) }
    enumOrNull<HighlightStyle>(highlightStyle)?.let { preferences.setHighlightStyle(it) }
}

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }
