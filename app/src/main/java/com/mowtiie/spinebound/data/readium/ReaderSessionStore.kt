package com.mowtiie.spinebound.data.readium

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

// position is where a newly created navigator should start.
class ReaderSession(val publication: Publication, @Volatile var position: Locator?)

// Open books, shared between the repository and the navigator fragment. Ids are random so that a fragment
// restored after the process died can never be handed a different book.
@Singleton
class ReaderSessionStore @Inject constructor() {
    private val sessions = ConcurrentHashMap<String, ReaderSession>()

    fun add(session: ReaderSession): String = UUID.randomUUID().toString().also { sessions[it] = session }

    fun get(id: String): ReaderSession? = sessions[id]

    fun close(id: String) {
        sessions.remove(id)?.publication?.close()
    }
}
