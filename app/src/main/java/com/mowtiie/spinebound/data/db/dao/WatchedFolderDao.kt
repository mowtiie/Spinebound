package com.mowtiie.spinebound.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
}
