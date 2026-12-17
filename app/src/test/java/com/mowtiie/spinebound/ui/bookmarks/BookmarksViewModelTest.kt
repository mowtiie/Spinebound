package com.mowtiie.spinebound.ui.bookmarks

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.spinebound.MainDispatcherRule
import com.mowtiie.spinebound.data.backup.BackupDocument
import com.mowtiie.spinebound.data.backup.BackupFiles
import com.mowtiie.spinebound.domain.model.Bookmark
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.fake.FakeBookRepository
import com.mowtiie.spinebound.fake.FakeBookmarkRepository
import com.mowtiie.spinebound.fake.FakeHighlightRepository
import com.mowtiie.spinebound.fake.testBook
import com.mowtiie.spinebound.fake.testLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BookmarksViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val books = FakeBookRepository()
    private val bookmarks = FakeBookmarkRepository()
    private val highlights = FakeHighlightRepository()
    private val savedState = SavedStateHandle()
    private val saved = mutableMapOf<String, String>()
    private val files = object : BackupFiles {
        override suspend fun write(uri: String, text: String): Boolean {
            saved[uri] = text
            return true
        }

        override suspend fun read(uri: String): String? = saved[uri]

        override suspend fun list(treeUri: String): List<BackupDocument>? = null

        override suspend fun create(treeUri: String, name: String, text: String): Boolean = false

        override suspend fun delete(uri: String) = Unit
    }

    private val emma = testBook(id = 1, title = "Emma", author = "Jane Austen")
    private val dracula = testBook(id = 2, title = "Dracula", author = "Bram Stoker")

    private fun bookmark(
        id: Long,
        bookId: Long,
        progression: Double,
        createdAt: Long,
        note: String? = null,
        chapter: String? = null
    ) = Bookmark(
        id = id,
        bookId = bookId,
        locator = testLocator(progression = progression),
        chapterTitle = chapter,
        snippet = null,
        progression = progression.toFloat(),
        createdAt = createdAt,
        note = note
    )

    private suspend fun TestScope.loadedViewModel(vararg all: Bookmark): BookmarksViewModel {
        bookmarks.bookmarks.value = all.toList()
        val viewModel = BookmarksViewModel(savedState, books, bookmarks, highlights, files, Dispatchers.Unconfined)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        books.emit(listOf(emma, dracula))
        return viewModel
    }

    @Test
    fun `is empty before any bookmark, and not while loading`() = runTest {
        val viewModel = BookmarksViewModel(savedState, books, bookmarks, highlights, files, Dispatchers.Unconfined)
        assertTrue(viewModel.uiState.value.isLoading)
        assertTrue(!viewModel.uiState.value.isEmpty)

        assertTrue(loadedViewModel().uiState.value.isEmpty)
    }

    @Test
    fun `lists the books with bookmarks and how many each has, the latest first`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 50),
            // Its book is gone.
            bookmark(4, bookId = 99, progression = 0.1, createdAt = 60)
        )

        val state = viewModel.uiState.value

        assertEquals(listOf(dracula, emma), state.books.map { it.book })
        assertEquals(listOf(1, 2), state.books.map { it.total })
        assertNull(state.selectedBook)
    }

    @Test
    fun `selecting a book shows its bookmarks in reading order, and going back lists the books`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 50)
        )

        viewModel.onBookSelected(1)
        assertEquals(emma, viewModel.uiState.value.selectedBook)
        assertEquals(listOf(2L, 1L), viewModel.uiState.value.selectedBookmarks.map { it.id })

        viewModel.onBackToBooks()
        assertNull(viewModel.uiState.value.selectedBook)
    }

    @Test
    fun `the books and a book's bookmarks can be sorted`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 50)
        )

        viewModel.onBookSortSelected(BookmarkBookSort.TITLE)
        assertEquals(listOf(dracula, emma), viewModel.uiState.value.books.map { it.book })
        viewModel.onBookSortSelected(BookmarkBookSort.MOST)
        assertEquals(listOf(emma, dracula), viewModel.uiState.value.books.map { it.book })

        viewModel.onBookSelected(1)
        viewModel.onBookmarkSortSelected(BookmarkSort.NEWEST)
        assertEquals(listOf(2L, 1L), viewModel.uiState.value.selectedBookmarks.map { it.id })
        viewModel.onBookmarkSortSelected(BookmarkSort.OLDEST)
        assertEquals(listOf(1L, 2L), viewModel.uiState.value.selectedBookmarks.map { it.id })
    }

    @Test
    fun `search finds books by title or author, and by what their bookmarks say`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10, note = "the ball"),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 50, chapter = "The castle")
        )

        viewModel.onQueryChanged("austen")
        // A book that is found itself keeps all its bookmarks.
        assertEquals(listOf(emma), viewModel.uiState.value.books.map { it.book })
        assertEquals(2, viewModel.uiState.value.books.single().bookmarks.size)

        viewModel.onQueryChanged("castle")
        assertEquals(listOf(dracula), viewModel.uiState.value.books.map { it.book })

        viewModel.onQueryChanged("ball")
        val found = viewModel.uiState.value.books.single()
        assertEquals(emma, found.book)
        // Found by one of its bookmarks, so only that one, of the two.
        assertEquals(1, found.bookmarks.size)
        assertEquals(2, found.total)

        viewModel.onQueryChanged("nothing like this")
        assertTrue(viewModel.uiState.value.books.isEmpty())
        assertTrue(viewModel.uiState.value.hasBookmarks)
    }

    @Test
    fun `inside a book the search narrows its bookmarks, unless the book itself was found`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10, note = "the ball"),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11)
        )
        viewModel.onBookSelected(1)

        viewModel.onQueryChanged("ball")
        assertEquals(listOf(1L), viewModel.uiState.value.selectedBookmarks.map { it.id })

        viewModel.onQueryChanged("emma")
        assertEquals(2, viewModel.uiState.value.selectedBookmarks.size)

        viewModel.onQueryChanged("zzz")
        assertTrue(viewModel.uiState.value.selectedBookmarks.isEmpty())
        assertEquals(emma, viewModel.uiState.value.selectedBook)
    }

    @Test
    fun `what was chosen is restored from saved state`() = runTest {
        val all = arrayOf(bookmark(1, bookId = 1, progression = 0.2, createdAt = 1))
        loadedViewModel(*all).apply {
            onBookSelected(1)
            onQueryChanged("emma")
            onBookSortSelected(BookmarkBookSort.AUTHOR)
        }

        val restored = loadedViewModel(*all).uiState.value

        assertEquals(emma, restored.selectedBook)
        assertEquals("emma", restored.query)
        assertEquals(BookmarkBookSort.AUTHOR, restored.bookSort)
    }

    @Test
    fun `a book whose last bookmark goes is no longer shown, and comes back with it`() = runTest {
        val only = bookmark(1, bookId = 1, progression = 0.2, createdAt = 1)
        val viewModel = loadedViewModel(only, bookmark(2, bookId = 2, progression = 0.2, createdAt = 2))
        viewModel.onBookSelected(1)
        assertEquals(emma, viewModel.uiState.value.selectedBook)

        viewModel.onDelete(only)
        assertNull(viewModel.uiState.value.selectedBook)
        assertEquals(listOf(dracula), viewModel.uiState.value.books.map { it.book })

        viewModel.onUndo(RemovedMarks(bookmarks = listOf(only)))
        assertEquals(emma, viewModel.uiState.value.selectedBook)
    }

    private suspend fun markPassage(bookId: Long, progression: Double, text: String, note: String? = null) =
        highlights.add(bookId, testLocator(progression = progression), text, HighlightColor.GREEN, note).id

    @Test
    fun `the chips choose the kinds, notes narrows them, and both work with the search`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.1, createdAt = 1),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 2, note = "ball"),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 3)
        )
        markPassage(1, 0.3, "Plain passage")
        markPassage(1, 0.4, "Noted passage", note = "dance")
        viewModel.onBookSelected(1)
        fun shown() = viewModel.uiState.value.run {
            selectedBookmarks.map { it.id } to selectedHighlights.map { it.text }
        }

        viewModel.onFilterToggled(MarkFilter.HIGHLIGHTS)
        assertEquals(emptyList<Long>() to listOf("Plain passage", "Noted passage"), shown())
        // A book with nothing of the kind chosen is left out, and the other kind is not counted.
        val group = viewModel.uiState.value.books.single()
        assertEquals(emma, group.book)
        assertEquals(0, group.total)
        assertEquals(2, group.totalHighlights)

        viewModel.onFilterToggled(MarkFilter.BOOKMARKS)
        assertEquals(listOf(1L, 2L) to listOf("Plain passage", "Noted passage"), shown())

        viewModel.onFilterToggled(MarkFilter.NOTES)
        assertEquals(listOf(2L) to listOf("Noted passage"), shown())

        viewModel.onFilterToggled(MarkFilter.HIGHLIGHTS)
        assertEquals(listOf(2L) to emptyList<String>(), shown())

        viewModel.onFilterToggled(MarkFilter.BOOKMARKS)
        viewModel.onQueryChanged("dance")
        assertEquals(emptyList<Long>() to listOf("Noted passage"), shown())

        viewModel.onFiltersCleared()
        assertEquals(emptySet<MarkFilter>(), viewModel.uiState.value.filters)
    }

    @Test
    fun `the chips are restored from saved state`() = runTest {
        val all = arrayOf(bookmark(1, bookId = 1, progression = 0.2, createdAt = 1))
        loadedViewModel(*all).onFilterToggled(MarkFilter.NOTES)

        val restored = loadedViewModel(*all).uiState.value

        assertEquals(setOf(MarkFilter.NOTES), restored.filters)
        assertTrue(restored.books.isEmpty())
        assertTrue(restored.hasBookmarks)
    }

    @Test
    fun `an export holds what the page shows, without bare bookmarks`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.1, createdAt = 1),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 2, note = "ball")
        )
        markPassage(1, 0.3, "Plain passage")
        markPassage(1, 0.4, "Noted passage", note = "dance")
        viewModel.onBookSelected(1)

        assertEquals(listOf(2L), viewModel.uiState.value.exportedBookmarks.map { it.id })
        assertEquals(2, viewModel.uiState.value.selectedHighlights.size)

        viewModel.onFilterToggled(MarkFilter.NOTES)
        viewModel.onFilterToggled(MarkFilter.HIGHLIGHTS)
        assertTrue(viewModel.uiState.value.exportedBookmarks.isEmpty())
        assertEquals(listOf("Noted passage"), viewModel.uiState.value.selectedHighlights.map { it.text })
        assertTrue(viewModel.uiState.value.hasNotesToExport)
    }

    @Test
    fun `saving notes writes them and says so once`() = runTest {
        val viewModel = loadedViewModel()

        viewModel.onSaveNotes("content://notes", "# Emma")

        assertEquals("# Emma", saved["content://notes"])
        assertEquals(true, viewModel.uiState.value.areNotesSaved)
        viewModel.onNotesNoticeShown()
        assertNull(viewModel.uiState.value.areNotesSaved)
    }

    @Test
    fun `a book with only highlights is listed, with both counts, and its page shows both`() = runTest {
        val viewModel = loadedViewModel(bookmark(1, bookId = 1, progression = 0.8, createdAt = 10))
        markPassage(1, 0.2, "A passage")
        markPassage(2, 0.5, "Another")

        val state = viewModel.uiState.value
        assertEquals(setOf(emma, dracula), state.books.map { it.book }.toSet())
        val emmaGroup = state.books.first { it.book == emma }
        assertEquals(1, emmaGroup.total)
        assertEquals(1, emmaGroup.totalHighlights)

        viewModel.onBookSelected(1)
        assertEquals(listOf("A passage"), viewModel.uiState.value.selectedHighlights.map { it.text })
        assertEquals(1, viewModel.uiState.value.selectedBookmarks.size)
    }

    @Test
    fun `search finds highlights by their words and notes, and a book is listed for them`() = runTest {
        val viewModel = loadedViewModel()
        markPassage(1, 0.2, "The ball was grand", note = "dance")
        markPassage(2, 0.5, "Other words")

        viewModel.onQueryChanged("dance")
        val found = viewModel.uiState.value.books.single()
        assertEquals(emma, found.book)
        assertEquals(1, found.highlights.size)

        viewModel.onQueryChanged("nothing like this")
        assertTrue(viewModel.uiState.value.books.isEmpty())
        assertTrue(viewModel.uiState.value.hasBookmarks)
    }

    @Test
    fun `a deleted highlight can be undone`() = runTest {
        val viewModel = loadedViewModel()
        markPassage(1, 0.2, "A passage")
        val highlight = highlights.highlights.value.single()

        viewModel.onDeleteHighlight(highlight)
        assertTrue(viewModel.uiState.value.isEmpty)
        assertEquals(1, viewModel.uiState.value.removed.count)

        viewModel.onUndo(viewModel.uiState.value.removed)
        assertEquals(0, viewModel.uiState.value.removed.count)
        assertEquals(1, viewModel.uiState.value.books.size)
    }

    @Test
    fun `a deleted bookmark can be undone, and expires`() = runTest {
        val first = bookmark(1, bookId = 1, progression = 0.1, createdAt = 1)
        val viewModel = loadedViewModel(first)

        viewModel.onDelete(first)
        assertEquals(listOf(first), viewModel.uiState.value.removed.bookmarks)
        assertTrue(viewModel.uiState.value.isEmpty)

        viewModel.onUndo(RemovedMarks(bookmarks = listOf(first)))
        assertEquals(0, viewModel.uiState.value.removed.count)
        assertEquals(1, viewModel.uiState.value.books.size)

        viewModel.onDelete(first)
        viewModel.onUndoExpired(RemovedMarks(bookmarks = listOf(first)))
        assertEquals(0, viewModel.uiState.value.removed.count)
        assertTrue(viewModel.uiState.value.isEmpty)
    }
}
