package com.mowtiie.spinebound.domain.model

// Entry names are persisted; renaming one resets that preference for existing users.

enum class BookSort {
    TITLE,
    AUTHOR,
    RECENTLY_READ,
    DATE_ADDED,
    RATING;

    // The way a field is usually read: names from A, and dates and ratings from the newest and the best.
    val defaultDirection: SortDirection
        get() = when (this) {
            TITLE, AUTHOR -> SortDirection.ASCENDING
            RECENTLY_READ, DATE_ADDED, RATING -> SortDirection.DESCENDING
        }
}

// Ascending is from the lowest: A to Z, the oldest date, the fewest stars.
enum class SortDirection { ASCENDING, DESCENDING }

// How History orders the books read. Last read is the one that goes in periods (Today, Yesterday and so on).
enum class HistorySort {
    LAST_READ,
    TITLE,
    AUTHOR,
    PROGRESS;

    val defaultDirection: SortDirection
        get() = when (this) {
            TITLE, AUTHOR -> SortDirection.ASCENDING
            LAST_READ, PROGRESS -> SortDirection.DESCENDING
        }
}

// COVERS is the grid with covers only, DETAILS the list with more about each book.
enum class LibraryLayout {
    GRID,
    COVERS,
    LIST,
    DETAILS;

    val isGrid: Boolean get() = this == GRID || this == COVERS
}

// How the grid and covers layouts show how far each book has been read.
enum class ProgressStyle {
    NONE,
    BAR,
    PERCENTAGE,
    BOTH;

    val showsBar: Boolean get() = this == BAR || this == BOTH
    val showsPercentage: Boolean get() = this == PERCENTAGE || this == BOTH
}

// The colors a passage can be marked with. Names are stored.
enum class HighlightColor { YELLOW, GREEN, BLUE, PINK }

// Filled behind the words, or a line under, through or waving under them. Names are stored.
enum class HighlightStyle { HIGHLIGHT, UNDERLINE, STRIKETHROUGH, SQUIGGLY }

// What the status bar under the page can say.
enum class StatusItem { CHAPTER, PAGE, PERCENT, CLOCK, BATTERY }

enum class ReaderTheme { AUTO, DAY, SEPIA, NIGHT, CUSTOM }

enum class ReaderFont { PUBLISHER_DEFAULT, SERIF, SANS_SERIF }

enum class ReadingMode { PAGINATED, SCROLL }

enum class TextAlignment { START, JUSTIFIED }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ContrastLevel { STANDARD, MEDIUM, HIGH }

enum class MissingBooksBehavior { KEEP, REMOVE }
