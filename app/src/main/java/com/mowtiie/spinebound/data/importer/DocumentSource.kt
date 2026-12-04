package com.mowtiie.spinebound.data.importer

data class DocumentInfo(val uri: String, val name: String, val size: Long)

enum class PermissionResult { GRANTED, LIMIT_REACHED, FAILED }

// Everything the importer needs from the Storage Access Framework.
interface DocumentSource {
    // Null when the file can no longer be read.
    suspend fun info(uri: String): DocumentInfo?

    // Every EPUB in the folder and its subfolders, or null when the folder cannot be listed completely.
    suspend fun listEpubs(treeUri: String): List<DocumentInfo>?

    suspend fun folderName(treeUri: String): String

    // Identifies the file behind a URI, whether it was picked directly or found in a folder.
    fun documentKey(uri: String): String

    fun displayPath(uri: String): String

    fun takePermission(uri: String): PermissionResult

    fun releasePermission(uri: String)

    // Every URI the app holds a lasting permission for.
    fun heldPermissions(): List<String>
}
