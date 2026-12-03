package com.mowtiie.spinebound.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = WatchedFolderEntity.TABLE_NAME,
    indices = [Index(value = [WatchedFolderEntity.COLUMN_TREE_URI], unique = true)]
)
data class WatchedFolderEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COLUMN_ID)
    val id: Long = 0,
    @ColumnInfo(name = COLUMN_TREE_URI)
    val treeUri: String,
    @ColumnInfo(name = COLUMN_DISPLAY_NAME)
    val displayName: String,
    @ColumnInfo(name = COLUMN_LAST_SCANNED_AT)
    val lastScannedAt: Long? = null
) {
    companion object {
        const val TABLE_NAME = "watched_folders"
        const val COLUMN_ID = "id"
        const val COLUMN_TREE_URI = "tree_uri"
        const val COLUMN_DISPLAY_NAME = "display_name"
        const val COLUMN_LAST_SCANNED_AT = "last_scanned_at"
    }
}
