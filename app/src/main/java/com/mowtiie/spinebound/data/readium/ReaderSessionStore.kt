package com.mowtiie.spinebound.data.readium

import com.mowtiie.spinebound.core.ApplicationScope
import com.mowtiie.spinebound.domain.model.TocEntry
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url

// What was worked out when a book was opened, which opening it again need not work out.
data class BookFacts(
    val contents: List<TocEntry>,
    val readingOrder: List<Url>,
    val isFixedLayout: Boolean,
    val isSearchable: Boolean,
    val hasVeryLongChapter: Boolean
)

// position is where a newly created navigator should start. A session with a key, which names the book and the
// state of its file, is kept for a while after it is closed, with its facts.
class ReaderSession(
    val publication: Publication,
    @Volatile var position: Locator?,
    val key: Any? = null,
    val facts: BookFacts? = null
)

// How long the book just left stays open, for the reader who comes straight back to it.
const val KEPT_BOOK_MILLIS = 60_000L

// Open books, shared between the repository and the navigator fragment. Ids are random so that a fragment
// restored after the process died can never be handed a different book.
@Singleton
class ReaderSessionStore @Inject constructor(@param:ApplicationScope private val scope: CoroutineScope) {
    private val sessions = ConcurrentHashMap<String, ReaderSession>()

    // The book just closed, still open: one at most.
    private var kept: ReaderSession? = null
    private var expiry: Job? = null

    fun add(session: ReaderSession): String = UUID.randomUUID().toString().also { sessions[it] = session }

    fun get(id: String): ReaderSession? = sessions[id]

    fun close(id: String) {
        val session = sessions.remove(id) ?: return
        if (session.key == null) session.publication.close() else keep(session)
    }

    // The kept book, if it is this one; it is the caller's from now on.
    @Synchronized
    fun take(key: Any): ReaderSession? = kept?.takeIf { it.key == key }?.also {
        kept = null
        expiry?.cancel()
    }

    // Also when memory is short, or another book is opened.
    @Synchronized
    fun releaseKept() {
        expiry?.cancel()
        kept?.publication?.close()
        kept = null
    }

    @Synchronized
    private fun keep(session: ReaderSession) {
        releaseKept()
        kept = session
        expiry = scope.launch {
            delay(KEPT_BOOK_MILLIS)
            releaseKept()
        }
    }
}
