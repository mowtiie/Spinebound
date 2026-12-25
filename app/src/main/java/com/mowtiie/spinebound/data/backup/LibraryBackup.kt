package com.mowtiie.spinebound.data.backup

import com.mowtiie.spinebound.data.preferences.StoredLook
import kotlinx.serialization.Serializable

// The backup file. Settings are kept as names, so a file from another version still imports what it can.
// The format and version have no defaults: a file without them is not a backup.
@Serializable
data class LibraryBackup(
    val format: String,
    val version: Int,
    val exportedAt: Long,
    val app: AppSettingsBackup,
    val reader: ReaderSettingsBackup,
    val books: List<BookBackup>,
    val autoBackup: AutoBackupChoices? = null
) {
    companion object {
        const val FORMAT = "spinebound-library"
        const val VERSION = 1
    }
}

@Serializable
data class AppSettingsBackup(
    val themeMode: String? = null,
    val dynamicColor: Boolean? = null,
    val contrastLevel: String? = null,
    val librarySort: String? = null,
    val librarySortDirection: String? = null,
    val historySort: String? = null,
    val historySortDirection: String? = null,
    val libraryLayout: String? = null,
    val libraryFilters: List<String>? = null,
    val continueReadingCarousel: Boolean? = null,
    val keepScreenOn: Boolean? = null,
    val volumeKeysTurnPages: Boolean? = null,
    val tapZonesEnabled: Boolean? = null,
    val tapZones: List<String>? = null,
    val swipeUp: String? = null,
    val swipeDown: String? = null,
    val volumeUp: String? = null,
    val volumeDown: String? = null,
    val statusHold: List<String>? = null,
    val autoScrollSpeed: Int? = null,
    val toolbarItems: List<String>? = null,
    val reversedContentsTabs: List<String>? = null,
    val missingBooksBehavior: String? = null,
    val favoritesOnly: Boolean? = null,
    // NO_GROUPING when the library is not grouped; missing only in an older file.
    val groupField: String? = null,
    val groupValue: String? = null,
    val railExpanded: Boolean? = null,
    val progressStyle: String? = null,
    val progressOnlyReading: Boolean? = null,
    val readAloudSpeed: Float? = null,
    val readAloudPitch: Float? = null,
    val readAloudVoices: Map<String, String>? = null
) {
    companion object {
        const val NO_GROUPING = "NONE"
    }
}

// The automatic backup settings that can travel. Access to its folder cannot.
@Serializable
data class AutoBackupChoices(val enabled: Boolean? = null, val frequency: String? = null, val kept: Int? = null)

@Serializable
data class ReaderSettingsBackup(
    val theme: String? = null,
    val fontSize: Float? = null,
    val font: String? = null,
    // Names written up to 1.2, read only where the file has no number.
    val lineSpacing: String? = null,
    val pageMargins: String? = null,
    val lineHeight: Float? = null,
    val letterSpacing: Float? = null,
    val paragraphSpacing: Float? = null,
    val paragraphIndent: Float? = null,
    val fontWeight: Float? = null,
    val sideMargin: Float? = null,
    val verticalMargin: Float? = null,
    val hyphenation: Boolean? = null,
    val textColor: Int? = null,
    val pageColor: Int? = null,
    val savedLooks: List<StoredLook>? = null,
    val statusBar: Boolean? = null,
    val statusItems: List<String>? = null,
    val brightnessSwipe: Boolean? = null,
    val warmth: Float? = null,
    val textAlignment: String? = null,
    val readingMode: String? = null,
    val publisherStyles: Boolean? = null,
    val highlightColor: String? = null,
    val highlightStyle: String? = null
)

@Serializable
data class BookBackup(
    val uri: String,
    val title: String,
    val author: String? = null,
    val description: String? = null,
    val publisher: String? = null,
    val language: String? = null,
    val fileSize: Long,
    val addedAt: Long,
    val lastOpenedAt: Long? = null,
    val progression: Float = 0f,
    // Readium's Locator JSON, as it is stored in the database.
    val locator: String? = null,
    val isFinished: Boolean = false,
    val isFavorite: Boolean = false,
    val rating: Int? = null,
    val series: String? = null,
    val seriesIndex: Double? = null,
    val subjects: List<String> = emptyList(),
    val subtitle: String? = null,
    val isbn: String? = null,
    val publishedAt: Long? = null,
    val translator: String? = null,
    val editor: String? = null,
    val illustrator: String? = null,
    // What the reader changed, kept apart so that the values above stay what the book says.
    val edits: BookEditsBackup? = null,
    val bookmarks: List<BookmarkBackup> = emptyList(),
    val highlights: List<HighlightBackup> = emptyList()
)

// Like the edits in the database: missing is not edited, and empty, or the cleared number or date, is cleared.
// The reader's own cover picture is not backed up.
@Serializable
data class BookEditsBackup(
    val title: String? = null,
    val subtitle: String? = null,
    val author: String? = null,
    val translator: String? = null,
    val editor: String? = null,
    val illustrator: String? = null,
    val description: String? = null,
    val publisher: String? = null,
    val language: String? = null,
    val isbn: String? = null,
    val publishedAt: Long? = null,
    val series: String? = null,
    val seriesIndex: Double? = null,
    val subjects: List<String>? = null
)

@Serializable
data class BookmarkBackup(
    val locator: String,
    val chapterTitle: String? = null,
    val snippet: String? = null,
    val progression: Float,
    val createdAt: Long,
    val note: String? = null
)

@Serializable
data class HighlightBackup(
    val locator: String,
    val text: String,
    val color: String,
    val note: String? = null,
    val progression: Float,
    val createdAt: Long,
    val style: String = "HIGHLIGHT"
)
