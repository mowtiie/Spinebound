package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.mowtiie.spinebound.data.db.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query(
        "SELECT * FROM ${BookmarkEntity.TABLE_NAME} WHERE ${BookmarkEntity.COLUMN_BOOK_ID} = :bookId " +
            "ORDER BY ${BookmarkEntity.COLUMN_PROGRESSION}"
    )
    fun observeForBook(bookId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM ${BookmarkEntity.TABLE_NAME}")
    fun observeAll(): Flow<List<BookmarkEntity>>

    // Every book's, for a backup.
    @Query("SELECT * FROM ${BookmarkEntity.TABLE_NAME}")
    suspend fun getAll(): List<BookmarkEntity>

    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Insert
    suspend fun insertAll(bookmarks: List<BookmarkEntity>)

    @Delete
    suspend fun delete(bookmark: BookmarkEntity)

    @Query("DELETE FROM ${BookmarkEntity.TABLE_NAME} WHERE ${BookmarkEntity.COLUMN_ID} IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
