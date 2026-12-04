package com.mowtiie.spinebound.ui.reader

import kotlin.math.abs
import kotlin.math.roundToInt

// Where a paginated resource is scrolled to, as read from its web view.
data class PageMetrics(val page: Int, val pageCount: Int) {
    // The same arithmetic Readium uses to turn a progression into a page.
    fun shows(progression: Double): Boolean = page == (progression * pageCount).roundToInt().coerceAtMost(pageCount - 1)

    companion object {
        // Prints "scrollLeft scrollWidth viewportWidth".
        const val SCRIPT =
            "(function(){var e=document.scrollingElement;return [e.scrollLeft,e.scrollWidth,window.innerWidth].join(' ')})()"

        // Null while the page is not ready. The web view returns the string wrapped in quotes.
        fun parse(result: String?): PageMetrics? {
            val values = result?.trim('"')?.split(' ')?.mapNotNull { it.toDoubleOrNull() } ?: return null
            if (values.size != 3) return null
            val (scrollLeft, scrollWidth, viewportWidth) = values
            if (viewportWidth <= 0 || scrollWidth < viewportWidth) return null
            // Right-to-left pages scroll into negative offsets.
            return PageMetrics(
                page = (abs(scrollLeft) / viewportWidth).roundToInt(),
                pageCount = (scrollWidth / viewportWidth).roundToInt()
            )
        }
    }
}
