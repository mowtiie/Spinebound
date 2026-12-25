package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.mowtiie.spinebound.data.db.entity.BookEntity
import kotlinx.coroutines.flow.Flow
import org.readium.r2.shared.publication.Locator

// A book found again: where it is now, and what goes with that.
data class BookRelink(
    val id: Long,
    val uri: String,
    val fileSize: Long,
    val folderId: Long?,
    // True for a removed book coming back, false for a missing one.
    val restores: Boolean,
    val coverChange: CoverChange? = null
)

// The cover to set, as long as the book still has the one it had when this one was read.
data class CoverChange(val id: Long, val previous: String?, val coverPath: String?)

@Dao
interface BookDao {
    // One transaction, so the library is observed once for the whole group. Returns the books changed: one that
    // meanwhile stopped waiting to be found is left alone.
    @Transaction
    suspend fun relink(relinks: List<BookRelink>): Set<Long> {
        val applied = mutableSetOf<Long>()
        for (relink in relinks) {
            val book = getById(relink.id) ?: continue
            val isWaiting = if (relink.restores) book.isRemoved else !book.isRemoved && book.isMissing
            // The address may have gone to another book since this one was matched.
            if (!isWaiting || isUriTaken(relink.uri, relink.id)) continue
            updateLocation(relink.id, relink.uri, relink.fileSize, relink.folderId)
            if (relink.restores) setRemoved(listOf(relink.id), false)
            relink.coverChange?.takeIf { it.previous == book.coverPath }?.let { setCoverPath(relink.id, it.coverPath) }
            applied += relink.id
        }
        return applied
    }

    @Query(
        "SELECT EXISTS(SELECT 1 FROM ${BookEntity.TABLE_NAME} WHERE ${BookEntity.COLUMN_URI} = :uri AND " +
            "${BookEntity.COLUMN_ID} != :id)"
    )
    suspend fun isUriTaken(uri: String, id: Long): Boolean

    // Returns the changes made, again in one transaction.
    @Transaction
    suspend fun setCovers(changes: List<CoverChange>): List<CoverChange> = changes.filter { change ->
        val book = getById(change.id)
        if (book == null || book.coverPath != change.previous) return@filter false
        setCoverPath(change.id, change.coverPath)
        true
    }

    @Query(
        "SELECT * FROM ${BookEntity.TABLE_NAME} WHERE ${BookEntity.COLUMN_IS_REMOVED} = 0 " +
            "ORDER BY ${BookEntity.COLUMN_ADDED_AT} DESC"
    )
    fun observeAll(): Flow<List<BookEntity>>

    @Query(
        "SELECT * FROM ${BookEntity.TABLE_NAME} " +
            "WHERE ${BookEntity.COLUMN_ID} = :id AND ${BookEntity.COLUMN_IS_REMOVED} = 0"
    )
    fun observeById(id: Long): Flow<BookEntity?>

    // Includes removed books: importing has to know about them.
    @Query("SELECT * FROM ${BookEntity.TABLE_NAME}")
    suspend fun getAll(): List<BookEntity>

    @Query("SELECT COUNT(*) FROM ${BookEntity.TABLE_NAME}")
    suspend fun count(): Int

    @Query("SELECT * FROM ${BookEntity.TABLE_NAME} WHERE ${BookEntity.COLUMN_ID} = :id")
    suspend fun getById(id: Long): BookEntity?

    // Returns the new row id, or -1 if a book with the same URI already exists.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(book: BookEntity): Long

    // One transaction, so the library is observed once for the whole group.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(books: List<BookEntity>): List<Long>

    @Update
    suspend fun update(book: BookEntity)

    @Delete
    suspend fun delete(book: BookEntity)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_AUTHOR} = :author, " +
            "${BookEntity.COLUMN_COVER_PATH} = :coverPath, ${BookEntity.COLUMN_SERIES} = :series, " +
            "${BookEntity.COLUMN_SERIES_INDEX} = :seriesIndex, ${BookEntity.COLUMN_SUBJECTS} = :subjects, " +
            "${BookEntity.COLUMN_SUBTITLE} = :subtitle, ${BookEntity.COLUMN_ISBN} = :isbn, " +
            "${BookEntity.COLUMN_PUBLISHED_AT} = :publishedAt, ${BookEntity.COLUMN_TRANSLATOR} = :translator, " +
            "${BookEntity.COLUMN_EDITOR} = :editor, ${BookEntity.COLUMN_ILLUSTRATOR} = :illustrator " +
            "WHERE ${BookEntity.COLUMN_ID} = :id"
    )
    suspend fun updateMetadata(
        id: Long,
        author: String?,
        coverPath: String?,
        series: String?,
        seriesIndex: Double?,
        subjects: List<String>?,
        subtitle: String?,
        isbn: String?,
        publishedAt: Long?,
        translator: String?,
        editor: String?,
        illustrator: String?
    )

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_LOCATOR_JSON} = :locator, " +
            "${BookEntity.COLUMN_PROGRESSION} = :progression, ${BookEntity.COLUMN_LAST_OPENED_AT} = :openedAt " +
            "WHERE ${BookEntity.COLUMN_ID} = :id"
    )
    suspend fun updatePosition(id: Long, locator: Locator?, progression: Float, openedAt: Long)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_LAST_OPENED_AT} = :openedAt " +
            "WHERE ${BookEntity.COLUMN_ID} = :id"
    )
    suspend fun markOpened(id: Long, openedAt: Long)

    // Only these columns, so a change made meanwhile to the rest of the row survives.
    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_URI} = :uri, " +
            "${BookEntity.COLUMN_FILE_SIZE} = :fileSize, ${BookEntity.COLUMN_FOLDER_ID} = :folderId, " +
            "${BookEntity.COLUMN_IS_MISSING} = 0 WHERE ${BookEntity.COLUMN_ID} = :id"
    )
    suspend fun updateLocation(id: Long, uri: String, fileSize: Long, folderId: Long?)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_COVER_PATH} = :coverPath " +
            "WHERE ${BookEntity.COLUMN_ID} = :id"
    )
    suspend fun setCoverPath(id: Long, coverPath: String?)

    // Does nothing if the removal was undone in the meantime. Returns the number of rows deleted.
    @Query(
        "DELETE FROM ${BookEntity.TABLE_NAME} WHERE ${BookEntity.COLUMN_ID} = :id " +
            "AND ${BookEntity.COLUMN_IS_REMOVED} = 1 AND ${BookEntity.COLUMN_FOLDER_ID} IS NULL " +
            "AND ${BookEntity.COLUMN_REMOVED_WITH_FOLDER} = 0"
    )
    suspend fun deleteRemoved(id: Long): Int

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_REMOVED} = :removed, " +
            "${BookEntity.COLUMN_REMOVED_WITH_FOLDER} = 0 WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setRemoved(ids: Collection<Long>, removed: Boolean)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_FOLDER_ID} = :folderId " +
            "WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setFolder(ids: Collection<Long>, folderId: Long)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_FINISHED} = :finished " +
            "WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setFinished(ids: Collection<Long>, finished: Boolean)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_MISSING} = :missing " +
            "WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setMissing(ids: Collection<Long>, missing: Boolean)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_FAVORITE} = :favorite " +
            "WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setFavorite(ids: Collection<Long>, favorite: Boolean)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_RATING} = :rating " +
            "WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setRating(ids: Collection<Long>, rating: Int?)

    // Opened before, so it counts as being read, with its place kept.
    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_FINISHED} = 0, " +
            "${BookEntity.COLUMN_LAST_OPENED_AT} = COALESCE(${BookEntity.COLUMN_LAST_OPENED_AT}, :now) " +
            "WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setReading(ids: Collection<Long>, now: Long)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_FINISHED} = 0, " +
            "${BookEntity.COLUMN_LAST_OPENED_AT} = NULL, ${BookEntity.COLUMN_PROGRESSION} = 0, " +
            "${BookEntity.COLUMN_LOCATOR_JSON} = NULL WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun setNotStarted(ids: Collection<Long>)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_FINISHED} = :finished, " +
            "${BookEntity.COLUMN_LAST_OPENED_AT} = :openedAt, ${BookEntity.COLUMN_PROGRESSION} = :progression, " +
            "${BookEntity.COLUMN_LOCATOR_JSON} = :locator WHERE ${BookEntity.COLUMN_ID} = :id"
    )
    suspend fun setReadingState(id: Long, finished: Boolean, openedAt: Long?, progression: Float, locator: Locator?)
}
