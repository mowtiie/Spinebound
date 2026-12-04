package com.mowtiie.spinebound.data.importer

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Held by everything that reads rows and then writes or deletes them based on what it saw.
@Singleton
class LibraryLock @Inject constructor() {
    private val mutex = Mutex()

    // Books removed while Undo is still offered, which may yet come back and need their files. Kept here
    // because everything that must respect them already holds this lock.
    val awaitingUndo: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    suspend fun <T> withLock(block: suspend () -> T): T = mutex.withLock { block() }
}
