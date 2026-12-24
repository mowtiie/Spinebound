package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.importer.DocumentInfo
import com.mowtiie.spinebound.data.importer.DocumentSource
import com.mowtiie.spinebound.data.importer.PermissionResult

// URIs look like "source:key", and the key is what identifies the file behind them.
class FakeDocumentSource : DocumentSource {
    val files = mutableMapOf<String, DocumentInfo>()
    val folders = mutableMapOf<String, List<DocumentInfo>?>()
    val released = mutableListOf<String>()
    var permissionResult = PermissionResult.GRANTED

    fun file(uri: String, size: Long = 100, name: String = "book.epub"): DocumentInfo =
        DocumentInfo(uri, name, size).also { files[uri] = it }

    override suspend fun info(uri: String): DocumentInfo? = files[uri]

    override suspend fun listEpubs(treeUri: String): List<DocumentInfo>? = folders[treeUri]

    override suspend fun folderName(treeUri: String): String = treeUri.substringAfter(':')

    override fun documentKey(uri: String): String = uri.substringAfter(':')

    override fun displayPath(uri: String): String = documentKey(uri)

    val held = mutableSetOf<String>()

    var onTakePermission: () -> Unit = {}

    override fun takePermission(uri: String): PermissionResult {
        onTakePermission()
        if (permissionResult == PermissionResult.GRANTED) held += uri
        return permissionResult
    }

    override fun releasePermission(uri: String) {
        held -= uri
        released += uri
    }

    override fun heldPermissions(): List<String> = held.toList()

    val writable = mutableSetOf<String>()

    override fun takeWritePermission(uri: String): PermissionResult =
        takePermission(uri).also { if (it == PermissionResult.GRANTED) writable += uri }

    override fun releaseWritePermission(uri: String) {
        writable -= uri
    }

    override fun isWritable(uri: String): Boolean = uri in writable
}
