package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mowtiie.spinebound.data.db.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM ${BookEntity.TABLE_NAME} ORDER BY ${BookEntity.COLUMN_ADDED_AT} DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM ${BookEntity.TABLE_NAME} WHERE ${BookEntity.COLUMN_ID} = :id")
    fun observeById(id: Long): Flow<BookEntity?>

    @Query("SELECT * FROM ${BookEntity.TABLE_NAME} WHERE ${BookEntity.COLUMN_URI} = :uri")
    suspend fun getByUri(uri: String): BookEntity?

    // Returns the new row id, or -1 if a book with the same URI already exists.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Delete
    suspend fun delete(book: BookEntity)
}
