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

// COVERS is the grid with covers only, DETAILS the list with more about each book.
enum class LibraryLayout {
    GRID,
    COVERS,
    LIST,
    DETAILS;

    val isGrid: Boolean get() = this == GRID || this == COVERS
}

// The parts of a book the library search can look in.
enum class SearchField { TITLE, AUTHOR, PUBLISHER, LANGUAGE, DESCRIPTION }

// The colors a passage can be marked with. Names are stored.
enum class HighlightColor { YELLOW, GREEN, BLUE, PINK }

// Filled behind the words, or a line under, through or waving under them. Names are stored.
enum class HighlightStyle { HIGHLIGHT, UNDERLINE, STRIKETHROUGH, SQUIGGLY }

enum class ReaderTheme { AUTO, DAY, SEPIA, NIGHT }

enum class ReaderFont { PUBLISHER_DEFAULT, SERIF, SANS_SERIF }

enum class ReadingMode { PAGINATED, SCROLL }

enum class SpacingPreset { COMPACT, NORMAL, RELAXED }

enum class TextAlignment { START, JUSTIFIED }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ContrastLevel { STANDARD, MEDIUM, HIGH }

enum class MissingBooksBehavior { KEEP, REMOVE }
