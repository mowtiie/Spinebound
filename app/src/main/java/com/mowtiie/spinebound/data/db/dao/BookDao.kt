package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mowtiie.spinebound.data.db.entity.BookEntity
import kotlinx.coroutines.flow.Flow
import org.readium.r2.shared.publication.Locator

@Dao
interface BookDao {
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
