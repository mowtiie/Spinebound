package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.mowtiie.spinebound.data.db.entity.BookEntity
import com.mowtiie.spinebound.data.db.entity.WatchedFolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchedFolderDao {
    @Query("SELECT * FROM ${WatchedFolderEntity.TABLE_NAME} ORDER BY ${WatchedFolderEntity.COLUMN_DISPLAY_NAME}")
    fun observeAll(): Flow<List<WatchedFolderEntity>>

    @Query("SELECT * FROM ${WatchedFolderEntity.TABLE_NAME}")
    suspend fun getAll(): List<WatchedFolderEntity>

    // Returns the new row id, or -1 if the folder is already watched.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(folder: WatchedFolderEntity): Long

    @Update
    suspend fun update(folder: WatchedFolderEntity)

    @Delete
    suspend fun delete(folder: WatchedFolderEntity)

    @Query(
        "UPDATE ${BookEntity.TABLE_NAME} SET ${BookEntity.COLUMN_IS_REMOVED} = 1, " +
            "${BookEntity.COLUMN_REMOVED_WITH_FOLDER} = 1 WHERE ${BookEntity.COLUMN_ID} IN (:ids)"
    )
    suspend fun markRemovedWithFolder(ids: Collection<Long>)

    @Query("DELETE FROM ${BookEntity.TABLE_NAME}")
    suspend fun deleteAllBooks()

    @Query("DELETE FROM ${WatchedFolderEntity.TABLE_NAME}")
    suspend fun deleteAll()

    // What belongs to a book goes with it.
    @Transaction
    suspend fun deleteLibrary() {
        deleteAllBooks()
        deleteAll()
    }

    // Together, so books are never left hidden from a folder that is still watched.
    @Transaction
    suspend fun deleteWithBooks(folder: WatchedFolderEntity, removedIds: Collection<Long>) {
        markRemovedWithFolder(removedIds)
        delete(folder)
    }
}
