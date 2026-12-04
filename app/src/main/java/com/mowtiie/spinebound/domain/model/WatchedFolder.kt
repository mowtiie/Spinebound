package com.mowtiie.spinebound.domain.model

data class WatchedFolder(
    val id: Long,
    val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long?,
    // Where it is, as shown to the user.
    val path: String
)
