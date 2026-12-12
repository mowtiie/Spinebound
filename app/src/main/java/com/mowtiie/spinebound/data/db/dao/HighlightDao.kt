package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mowtiie.spinebound.data.db.entity.HighlightEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HighlightDao {
    @Query(
        "SELECT * FROM ${HighlightEntity.TABLE_NAME} WHERE ${HighlightEntity.COLUMN_BOOK_ID} = :bookId " +
            "ORDER BY ${HighlightEntity.COLUMN_PROGRESSION}"
    )
    fun observeForBook(bookId: Long): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM ${HighlightEntity.TABLE_NAME}")
    fun observeAll(): Flow<List<HighlightEntity>>

    // Every book's, for a backup.
    @Query("SELECT * FROM ${HighlightEntity.TABLE_NAME}")
    suspend fun getAll(): List<HighlightEntity>

    @Query("SELECT * FROM ${HighlightEntity.TABLE_NAME} WHERE ${HighlightEntity.COLUMN_ID} = :id")
    suspend fun getById(id: Long): HighlightEntity?

    // The one already there for this exact passage, if any.
    @Query(
        "SELECT * FROM ${HighlightEntity.TABLE_NAME} WHERE ${HighlightEntity.COLUMN_BOOK_ID} = :bookId " +
            "AND ${HighlightEntity.COLUMN_LOCATOR_JSON} = :locatorJson LIMIT 1"
    )
    suspend fun findByLocator(bookId: Long, locatorJson: String): HighlightEntity?

    @Insert
    suspend fun insert(highlight: HighlightEntity): Long

    @Insert
    suspend fun insertAll(highlights: List<HighlightEntity>)

    @Query(
        "UPDATE ${HighlightEntity.TABLE_NAME} SET ${HighlightEntity.COLUMN_COLOR} = :color " +
            "WHERE ${HighlightEntity.COLUMN_ID} = :id"
    )
    suspend fun setColor(id: Long, color: String)

    @Query(
        "UPDATE ${HighlightEntity.TABLE_NAME} SET ${HighlightEntity.COLUMN_STYLE} = :style " +
            "WHERE ${HighlightEntity.COLUMN_ID} = :id"
    )
    suspend fun setStyle(id: Long, style: String)

    @Query(
        "UPDATE ${HighlightEntity.TABLE_NAME} SET ${HighlightEntity.COLUMN_NOTE} = :note " +
            "WHERE ${HighlightEntity.COLUMN_ID} = :id"
    )
    suspend fun setNote(id: Long, note: String?)

    @Query("DELETE FROM ${HighlightEntity.TABLE_NAME} WHERE ${HighlightEntity.COLUMN_ID} IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
