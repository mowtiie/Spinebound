package com.mowtiie.spinebound.core

import android.os.Trace
import java.util.concurrent.atomic.AtomicInteger

// Marks the stages of opening a book in system traces, which the benchmarks read (see docs/PERFORMANCE.md).
// Asynchronous sections, since a stage can move between threads; they cost next to nothing when nothing traces.
object Traces {
    const val OPEN_BOOK = "SB.openBook"
    const val LOOKUP = "SB.open.lookup"
    const val FILE_CHECK = "SB.open.fileCheck"
    const val PARSE = "SB.open.parse"
    const val POSITIONS = "SB.open.positions"
    const val CONTENTS = "SB.open.contents"
    const val LONG_CHAPTER = "SB.open.longChapter"
    const val WRITES = "SB.open.writes"
    const val NAVIGATOR = "SB.reader.navigator"
    const val FIRST_PAGE = "SB.reader.firstPage"
    const val SETTLE = "SB.reader.settle"
    const val PICTURE_COLORS = "SB.pictureColors"

    private val cookies = AtomicInteger()

    // Returns what end() needs to close this very section.
    fun begin(name: String): Int = cookies.incrementAndGet().also { Trace.beginAsyncSection(name, it) }

    fun end(name: String, cookie: Int) = Trace.endAsyncSection(name, cookie)
}

inline fun <T> traced(name: String, block: () -> T): T {
    val cookie = Traces.begin(name)
    try {
        return block()
    } finally {
        Traces.end(name, cookie)
    }
}
