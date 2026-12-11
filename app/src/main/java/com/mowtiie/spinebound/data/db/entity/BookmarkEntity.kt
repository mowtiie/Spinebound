package com.mowtiie.spinebound.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = BookmarkEntity.TABLE_NAME,
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = [BookEntity.COLUMN_ID],
            childColumns = [BookmarkEntity.COLUMN_BOOK_ID],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = [BookmarkEntity.COLUMN_BOOK_ID])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COLUMN_ID)
    val id: Long = 0,
    @ColumnInfo(name = COLUMN_BOOK_ID)
    val bookId: Long,
    // Raw JSON, not a Locator: a non-null converted column would make one unreadable row fail the whole query.
    @ColumnInfo(name = COLUMN_LOCATOR_JSON)
    val locatorJson: String,
    @ColumnInfo(name = COLUMN_CHAPTER_TITLE)
    val chapterTitle: String? = null,
    @ColumnInfo(name = COLUMN_SNIPPET)
    val snippet: String? = null,
    @ColumnInfo(name = COLUMN_PROGRESSION)
    val progression: Float,
    @ColumnInfo(name = COLUMN_CREATED_AT)
    val createdAt: Long,
    // What the reader wrote when adding it, if anything.
    @ColumnInfo(name = COLUMN_NOTE)
    val note: String? = null
) {
    companion object {
        const val TABLE_NAME = "bookmarks"
        const val COLUMN_ID = "id"
        const val COLUMN_BOOK_ID = "book_id"
        const val COLUMN_LOCATOR_JSON = "locator_json"
        const val COLUMN_CHAPTER_TITLE = "chapter_title"
        const val COLUMN_SNIPPET = "snippet"
        const val COLUMN_PROGRESSION = "progression"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_NOTE = "note"
    }
}
