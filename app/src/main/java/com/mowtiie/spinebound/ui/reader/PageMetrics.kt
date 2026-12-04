package com.mowtiie.spinebound.ui.reader

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

// What a web view currently shows of its resource.
sealed interface ViewMetrics {
    // Whether this is the place for the given progression.
    fun shows(progression: Double): Boolean

    // What to ask Readium for so that it goes there.
    fun request(progression: Double): Double = progression

    // Whether the spot at this progression is on screen.
    fun contains(progression: Double): Boolean = shows(progression)
}

// A paginated resource, scrolled sideways.
data class PageMetrics(val page: Int, val pageCount: Int) : ViewMetrics {
    override fun shows(progression: Double): Boolean = page == pageContaining(progression)

    // Readium goes to the nearest page start, so it is given the exact start of the wanted page.
    override fun request(progression: Double): Double = pageContaining(progression).toDouble() / pageCount

    // The page holding the spot, not the nearest page start, which after a reflow can be one past it. The
    // slack covers rounding in a progression that was itself a page start.
    private fun pageContaining(progression: Double): Int =
        floor(progression * pageCount + PAGE_SLACK).toInt().coerceIn(0, pageCount - 1)

    companion object {
        private const val PAGE_SLACK = 0.1

        // Prints "scrollLeft scrollWidth viewportWidth".
        const val SCRIPT =
            "(function(){var e=document.scrollingElement;return [e.scrollLeft,e.scrollWidth,window.innerWidth].join(' ')})()"

        // Null while the page is not ready.
        fun parse(result: String?): PageMetrics? {
            val (scrollLeft, scrollWidth, viewportWidth) = numbers(result) ?: return null
            if (viewportWidth <= 0 || scrollWidth < viewportWidth) return null
            // Right-to-left pages scroll into negative offsets.
            return PageMetrics(
                page = (abs(scrollLeft) / viewportWidth).roundToInt(),
                pageCount = (scrollWidth / viewportWidth).roundToInt()
            )
        }
    }
}

// A scrolled resource. Its progression is the top of the window over the whole height.
data class ScrollMetrics(val top: Double, val height: Double, val viewport: Double) : ViewMetrics {
    val isAtEnd: Boolean get() = top + viewport >= height - END_SLACK

    override fun shows(progression: Double): Boolean {
        val target = (progression * height).coerceIn(0.0, (height - viewport).coerceAtLeast(0.0))
        return abs(top - target) <= viewport * POSITION_SLACK
    }

    override fun contains(progression: Double): Boolean {
        val spot = progression * height
        return spot >= top - viewport * POSITION_SLACK && spot < top + viewport * (1 - POSITION_SLACK)
    }

    companion object {
        private const val END_SLACK = 2.0
        private const val POSITION_SLACK = 0.05

        // Prints "scrollTop scrollHeight viewportHeight".
        const val SCRIPT =
            "(function(){var e=document.scrollingElement;return [e.scrollTop,e.scrollHeight,window.innerHeight].join(' ')})()"

        fun parse(result: String?): ScrollMetrics? {
            val (top, height, viewport) = numbers(result) ?: return null
            if (viewport <= 0 || height <= 0) return null
            return ScrollMetrics(top, height, viewport)
        }
    }
}

// The web view returns the script's string wrapped in quotes.
private fun numbers(result: String?): List<Double>? =
    result?.trim('"')?.split(' ')?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.size == 3 }

// Whether the file at this index of a fixed-layout book shows the last page. In spreads the first page stands
// alone and the rest pair up, reported by the left one, so an odd count ends on the second to last.
fun isLastFixedPage(index: Int, count: Int, hasTwoPages: Boolean): Boolean =
    index >= 0 && (index == count - 1 || (hasTwoPages && count >= 3 && count % 2 == 1 && index == count - 2))

// The file beside the reported one in a fixed-layout spread, or null where it stands alone. Readium reports
// the left page, which is the earlier one except in right-to-left books.
fun facingFixedPage(index: Int, count: Int, isRightToLeft: Boolean): Int? {
    // The first page stands alone, then pages pair up as (1, 2), (3, 4) and so on.
    val other = if (isRightToLeft) index - 1 else index + 1
    val first = minOf(index, other)
    return other.takeIf { index >= 0 && first >= 1 && first % 2 == 1 && maxOf(index, other) < count }
}
