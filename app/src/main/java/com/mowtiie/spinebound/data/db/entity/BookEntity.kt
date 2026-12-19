package com.mowtiie.spinebound.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.readium.r2.shared.publication.Locator

@Entity(
    tableName = BookEntity.TABLE_NAME,
    foreignKeys = [
        ForeignKey(
            entity = WatchedFolderEntity::class,
            parentColumns = [WatchedFolderEntity.COLUMN_ID],
            childColumns = [BookEntity.COLUMN_FOLDER_ID],
            // Removing a watched folder must keep the books and their reading positions.
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = [BookEntity.COLUMN_URI], unique = true),
        Index(value = [BookEntity.COLUMN_LAST_OPENED_AT]),
        Index(value = [BookEntity.COLUMN_FOLDER_ID])
    ]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COLUMN_ID)
    val id: Long = 0,
    @ColumnInfo(name = COLUMN_URI)
    val uri: String,
    @ColumnInfo(name = COLUMN_TITLE)
    val title: String,
    @ColumnInfo(name = COLUMN_AUTHOR)
    val author: String? = null,
    @ColumnInfo(name = COLUMN_DESCRIPTION)
    val description: String? = null,
    @ColumnInfo(name = COLUMN_PUBLISHER)
    val publisher: String? = null,
    @ColumnInfo(name = COLUMN_LANGUAGE)
    val language: String? = null,
    @ColumnInfo(name = COLUMN_COVER_PATH)
    val coverPath: String? = null,
    @ColumnInfo(name = COLUMN_FILE_SIZE)
    val fileSize: Long,
    @ColumnInfo(name = COLUMN_ADDED_AT)
    val addedAt: Long,
    @ColumnInfo(name = COLUMN_LAST_OPENED_AT)
    val lastOpenedAt: Long? = null,
    @ColumnInfo(name = COLUMN_PROGRESSION)
    val progression: Float = 0f,
    @ColumnInfo(name = COLUMN_LOCATOR_JSON)
    val locator: Locator? = null,
    @ColumnInfo(name = COLUMN_IS_FINISHED)
    val isFinished: Boolean = false,
    @ColumnInfo(name = COLUMN_IS_MISSING)
    val isMissing: Boolean = false,
    @ColumnInfo(name = COLUMN_FOLDER_ID)
    val folderId: Long? = null,
    // Removed books stay as rows so a folder rescan does not add them again.
    @ColumnInfo(name = COLUMN_IS_REMOVED, defaultValue = "0")
    val isRemoved: Boolean = false,
    // Removed along with its watched folder, so adding that folder or the file again brings it back.
    @ColumnInfo(name = COLUMN_REMOVED_WITH_FOLDER, defaultValue = "0")
    val removedWithFolder: Boolean = false,
    @ColumnInfo(name = COLUMN_IS_FAVORITE, defaultValue = "0")
    val isFavorite: Boolean = false,
    // 1 to 5; null when the book has not been rated.
    @ColumnInfo(name = COLUMN_RATING)
    val rating: Int? = null,
    @ColumnInfo(name = COLUMN_SERIES)
    val series: String? = null,
    // Where the book comes in its series, as the book declares it; may be fractional.
    @ColumnInfo(name = COLUMN_SERIES_INDEX)
    val seriesIndex: Double? = null,
    // The subjects the book declares, shown as tags.
    @ColumnInfo(name = COLUMN_SUBJECTS)
    val subjects: List<String>? = null,
    @ColumnInfo(name = COLUMN_SUBTITLE)
    val subtitle: String? = null,
    @ColumnInfo(name = COLUMN_ISBN)
    val isbn: String? = null,
    @ColumnInfo(name = COLUMN_PUBLISHED_AT)
    val publishedAt: Long? = null,
    // Like the author, each holds every name, joined with commas.
    @ColumnInfo(name = COLUMN_TRANSLATOR)
    val translator: String? = null,
    @ColumnInfo(name = COLUMN_EDITOR)
    val editor: String? = null,
    @ColumnInfo(name = COLUMN_ILLUSTRATOR)
    val illustrator: String? = null
) {
    companion object {
        const val TABLE_NAME = "books"
        const val COLUMN_ID = "id"
        const val COLUMN_URI = "uri"
        const val COLUMN_TITLE = "title"
        const val COLUMN_AUTHOR = "author"
        const val COLUMN_DESCRIPTION = "description"
        const val COLUMN_PUBLISHER = "publisher"
        const val COLUMN_LANGUAGE = "language"
        const val COLUMN_COVER_PATH = "cover_path"
        const val COLUMN_FILE_SIZE = "file_size"
        const val COLUMN_ADDED_AT = "added_at"
        const val COLUMN_LAST_OPENED_AT = "last_opened_at"
        const val COLUMN_PROGRESSION = "progression"
        const val COLUMN_LOCATOR_JSON = "locator_json"
        const val COLUMN_IS_FINISHED = "is_finished"
        const val COLUMN_IS_MISSING = "is_missing"
        const val COLUMN_FOLDER_ID = "folder_id"
        const val COLUMN_IS_REMOVED = "is_removed"
        const val COLUMN_REMOVED_WITH_FOLDER = "removed_with_folder"
        const val COLUMN_IS_FAVORITE = "is_favorite"
        const val COLUMN_RATING = "rating"
        const val COLUMN_SERIES = "series"
        const val COLUMN_SERIES_INDEX = "series_index"
        const val COLUMN_SUBJECTS = "subjects"
        const val COLUMN_SUBTITLE = "subtitle"
        const val COLUMN_ISBN = "isbn"
        const val COLUMN_PUBLISHED_AT = "published_at"
        const val COLUMN_TRANSLATOR = "translator"
        const val COLUMN_EDITOR = "editor"
        const val COLUMN_ILLUSTRATOR = "illustrator"
    }
}
