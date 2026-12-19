package com.mowtiie.spinebound.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// What the reader changed about a book. A null column was not edited and shows what the book says; an empty text,
// an empty list or the cleared number (see BookEdits) means the reader cleared it. The book's own row is left as it
// is read from the file, so a rescan or a refresh never overwrites an edit.
@Entity(
    tableName = BookEditsEntity.TABLE_NAME,
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = [BookEntity.COLUMN_ID],
            childColumns = [BookEditsEntity.COLUMN_BOOK_ID],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class BookEditsEntity(
    @PrimaryKey
    @ColumnInfo(name = COLUMN_BOOK_ID)
    val bookId: Long,
    @ColumnInfo(name = COLUMN_TITLE)
    val title: String? = null,
    @ColumnInfo(name = COLUMN_SUBTITLE)
    val subtitle: String? = null,
    @ColumnInfo(name = COLUMN_AUTHOR)
    val author: String? = null,
    @ColumnInfo(name = COLUMN_TRANSLATOR)
    val translator: String? = null,
    @ColumnInfo(name = COLUMN_EDITOR)
    val editor: String? = null,
    @ColumnInfo(name = COLUMN_ILLUSTRATOR)
    val illustrator: String? = null,
    @ColumnInfo(name = COLUMN_DESCRIPTION)
    val description: String? = null,
    @ColumnInfo(name = COLUMN_PUBLISHER)
    val publisher: String? = null,
    @ColumnInfo(name = COLUMN_LANGUAGE)
    val language: String? = null,
    @ColumnInfo(name = COLUMN_ISBN)
    val isbn: String? = null,
    @ColumnInfo(name = COLUMN_PUBLISHED_AT)
    val publishedAt: Long? = null,
    @ColumnInfo(name = COLUMN_SERIES)
    val series: String? = null,
    @ColumnInfo(name = COLUMN_SERIES_INDEX)
    val seriesIndex: Double? = null,
    @ColumnInfo(name = COLUMN_SUBJECTS)
    val subjects: List<String>? = null,
    // The picture the reader chose, a file of its own that is deleted with the edit.
    @ColumnInfo(name = COLUMN_COVER_PATH)
    val coverPath: String? = null
) {
    companion object {
        const val TABLE_NAME = "book_edits"
        const val COLUMN_BOOK_ID = "book_id"
        const val COLUMN_TITLE = "title"
        const val COLUMN_SUBTITLE = "subtitle"
        const val COLUMN_AUTHOR = "author"
        const val COLUMN_TRANSLATOR = "translator"
        const val COLUMN_EDITOR = "editor"
        const val COLUMN_ILLUSTRATOR = "illustrator"
        const val COLUMN_DESCRIPTION = "description"
        const val COLUMN_PUBLISHER = "publisher"
        const val COLUMN_LANGUAGE = "language"
        const val COLUMN_ISBN = "isbn"
        const val COLUMN_PUBLISHED_AT = "published_at"
        const val COLUMN_SERIES = "series"
        const val COLUMN_SERIES_INDEX = "series_index"
        const val COLUMN_SUBJECTS = "subjects"
        const val COLUMN_COVER_PATH = "cover_path"
    }
}
