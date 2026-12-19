package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mowtiie.spinebound.data.db.entity.BookEditsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookEditsDao {
    @Query("SELECT * FROM ${BookEditsEntity.TABLE_NAME}")
    fun observeAll(): Flow<List<BookEditsEntity>>

    @Query("SELECT * FROM ${BookEditsEntity.TABLE_NAME} WHERE ${BookEditsEntity.COLUMN_BOOK_ID} = :bookId")
    fun observeByBookId(bookId: Long): Flow<BookEditsEntity?>

    @Query("SELECT * FROM ${BookEditsEntity.TABLE_NAME}")
    suspend fun getAll(): List<BookEditsEntity>

    @Query("SELECT * FROM ${BookEditsEntity.TABLE_NAME} WHERE ${BookEditsEntity.COLUMN_BOOK_ID} = :bookId")
    suspend fun getByBookId(bookId: Long): BookEditsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(edits: BookEditsEntity)

    @Query("DELETE FROM ${BookEditsEntity.TABLE_NAME} WHERE ${BookEditsEntity.COLUMN_BOOK_ID} = :bookId")
    suspend fun delete(bookId: Long)
}
