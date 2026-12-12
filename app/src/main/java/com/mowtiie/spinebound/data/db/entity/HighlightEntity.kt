package com.mowtiie.spinebound.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = HighlightEntity.TABLE_NAME,
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = [BookEntity.COLUMN_ID],
            childColumns = [HighlightEntity.COLUMN_BOOK_ID],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = [HighlightEntity.COLUMN_BOOK_ID])]
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COLUMN_ID)
    val id: Long = 0,
    @ColumnInfo(name = COLUMN_BOOK_ID)
    val bookId: Long,
    // Raw JSON, as for bookmarks, so that one unreadable row cannot fail the whole query.
    @ColumnInfo(name = COLUMN_LOCATOR_JSON)
    val locatorJson: String,
    // The words that were selected.
    @ColumnInfo(name = COLUMN_TEXT)
    val text: String,
    // A HighlightColor name.
    @ColumnInfo(name = COLUMN_COLOR)
    val color: String,
    @ColumnInfo(name = COLUMN_NOTE)
    val note: String? = null,
    // How far into the book it is, to list the highlights in reading order.
    @ColumnInfo(name = COLUMN_PROGRESSION)
    val progression: Float,
    @ColumnInfo(name = COLUMN_CREATED_AT)
    val createdAt: Long,
    // A HighlightStyle name.
    @ColumnInfo(name = COLUMN_STYLE, defaultValue = DEFAULT_STYLE)
    val style: String = DEFAULT_STYLE
) {
    companion object {
        const val TABLE_NAME = "highlights"
        const val COLUMN_ID = "id"
        const val COLUMN_BOOK_ID = "book_id"
        const val COLUMN_LOCATOR_JSON = "locator_json"
        const val COLUMN_TEXT = "text"
        const val COLUMN_COLOR = "color"
        const val COLUMN_NOTE = "note"
        const val COLUMN_PROGRESSION = "progression"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_STYLE = "style"
        const val DEFAULT_STYLE = "HIGHLIGHT"
    }
}
