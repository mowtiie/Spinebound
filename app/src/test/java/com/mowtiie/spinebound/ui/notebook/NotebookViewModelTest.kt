package com.mowtiie.spinebound.ui.notebook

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
class NotebookViewModelTest {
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

    private suspend fun TestScope.loadedViewModel(vararg all: Bookmark): NotebookViewModel {
        bookmarks.bookmarks.value = all.toList()
        val viewModel = NotebookViewModel(savedState, books, bookmarks, highlights, files, Dispatchers.Unconfined)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        books.emit(listOf(emma, dracula))
        return viewModel
    }

    @Test
    fun `is empty before any bookmark, and not while loading`() = runTest {
        val viewModel = NotebookViewModel(savedState, books, bookmarks, highlights, files, Dispatchers.Unconfined)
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
        assertEquals(listOf(1, 2), state.books.map { it.bookmarks.size })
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
    fun `search finds books by title or author, and marks by what they say, grouped by book`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.8, createdAt = 10, note = "the ball"),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11),
            bookmark(3, bookId = 2, progression = 0.5, createdAt = 50, chapter = "The castle")
        )
        fun found() = viewModel.uiState.value.searchResults

        // Nothing is looked for until there is something to look for.
        assertTrue(found().isEmpty())

        viewModel.onQueryChanged("austen")
        // Found by the author alone: the book, with none of its marks.
        assertEquals(listOf(emma), found().map { it.marks.book })
        assertTrue(found().single().isBookMatch)
        assertTrue(found().single().marks.bookmarks.isEmpty())

        viewModel.onQueryChanged("castle")
        assertEquals(listOf(dracula), found().map { it.marks.book })
        assertEquals(listOf(3L), found().single().marks.bookmarks.map { it.id })
        assertTrue(!found().single().isBookMatch)

        viewModel.onQueryChanged("ball")
        assertEquals(listOf(1L), found().single().marks.bookmarks.map { it.id })

        viewModel.onQueryChanged("nothing like this")
        assertTrue(found().isEmpty())
        assertTrue(viewModel.uiState.value.hasBookmarks)
    }

    @Test
    fun `the search ignores the tab, and leaves the lists as they were`() = runTest {
        val viewModel = loadedViewModel(bookmark(1, bookId = 1, progression = 0.8, createdAt = 10, note = "the ball"))
        markPassage(2, 0.5, "A ball too")
        viewModel.onTabSelected(NotebookTab.HIGHLIGHTS)

        viewModel.onQueryChanged("ball")

        assertEquals(setOf(emma, dracula), viewModel.uiState.value.searchResults.map { it.marks.book }.toSet())
        // Only Dracula has a highlight, which is what the tab lists.
        assertEquals(listOf(dracula), viewModel.uiState.value.books.map { it.book })
    }

    @Test
    fun `the scopes say where to look, and with none the books' titles count too`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.1, createdAt = 1, chapter = "Dance lessons"),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 2, note = "dance")
        )
        markPassage(1, 0.3, "They dance", note = "ball")
        fun found() = viewModel.uiState.value.searchResults.singleOrNull()?.marks
        viewModel.onQueryChanged("dance")

        viewModel.onSearchScopeToggled(NotebookSearchScope.BOOKMARKS)
        assertEquals(listOf(1L), found()?.bookmarks?.map { it.id })
        assertEquals(0, found()?.highlights?.size)

        viewModel.onSearchScopeToggled(NotebookSearchScope.BOOKMARKS)
        viewModel.onSearchScopeToggled(NotebookSearchScope.HIGHLIGHTS)
        assertEquals(0, found()?.bookmarks?.size)
        assertEquals(listOf("They dance"), found()?.highlights?.map { it.text })

        // Notes: the note of a bookmark and the note of a highlight, and nothing else.
        viewModel.onSearchScopeToggled(NotebookSearchScope.HIGHLIGHTS)
        viewModel.onSearchScopeToggled(NotebookSearchScope.NOTES)
        assertEquals(listOf(2L), found()?.bookmarks?.map { it.id })
        assertEquals(0, found()?.highlights?.size)
        viewModel.onQueryChanged("ball")
        assertEquals(listOf("They dance"), found()?.highlights?.map { it.text })

        // A title is looked for only when nothing is chosen.
        viewModel.onQueryChanged("emma")
        assertTrue(viewModel.uiState.value.searchResults.isEmpty())
        viewModel.onSearchScopeToggled(NotebookSearchScope.NOTES)
        assertTrue(viewModel.uiState.value.searchResults.single().isBookMatch)
    }

    @Test
    fun `search results follow the book sort`() = runTest {
        val viewModel = loadedViewModel(
            bookmark(1, bookId = 1, progression = 0.1, createdAt = 10, note = "x"),
            bookmark(2, bookId = 1, progression = 0.2, createdAt = 11, note = "x"),
            bookmark(3, bookId = 2, progression = 0.1, createdAt = 50, note = "x")
        )
        viewModel.onQueryChanged("x")
        // The latest marked first.
        assertEquals(listOf(dracula, emma), viewModel.uiState.value.searchResults.map { it.marks.book })

        // The most marks first.
        viewModel.onBookSortSelected(BookmarkBookSort.MOST)
        assertEquals(listOf(emma, dracula), viewModel.uiState.value.searchResults.map { it.marks.book })
    }

    @Test
    fun `what was chosen is restored from saved state`() = runTest {
        val all = arrayOf(bookmark(1, bookId = 1, progression = 0.2, createdAt = 1))
        loadedViewModel(*all).apply {
            onBookSelected(1)
            onQueryChanged("emma")
            onBookSortSelected(BookmarkBookSort.AUTHOR)
            onTabSelected(NotebookTab.NOTES)
            onSearchScopeToggled(NotebookSearchScope.HIGHLIGHTS)
        }

        val restored = loadedViewModel(*all).uiState.value

        assertEquals(emma, restored.selectedBook)
        assertEquals("emma", restored.query)
        assertEquals(BookmarkBookSort.AUTHOR, restored.bookSort)
        assertEquals(NotebookTab.NOTES, restored.tab)
        assertEquals(setOf(NotebookSearchScope.HIGHLIGHTS), restored.searchScopes)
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
    fun `the tabs choose the kind, and notes lists what has a note of either kind`() = runTest {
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

        // Bookmarks first.
        assertEquals(NotebookTab.BOOKMARKS, viewModel.uiState.value.tab)
        assertEquals(listOf(1L, 2L) to emptyList<String>(), shown())
        assertEquals(setOf(emma, dracula), viewModel.uiState.value.books.map { it.book }.toSet())

        viewModel.onTabSelected(NotebookTab.HIGHLIGHTS)
        assertEquals(emptyList<Long>() to listOf("Plain passage", "Noted passage"), shown())
        // A book with nothing of the kind is left out, and the other kind is not counted.
        val group = viewModel.uiState.value.books.single()
        assertEquals(emma, group.book)
        assertEquals(0, group.bookmarks.size)
        assertEquals(2, group.highlights.size)

        viewModel.onTabSelected(NotebookTab.NOTES)
        assertEquals(listOf(2L) to listOf("Noted passage"), shown())
        assertEquals(listOf(emma), viewModel.uiState.value.books.map { it.book })
    }

    @Test
    fun `the tab is restored from saved state`() = runTest {
        val all = arrayOf(bookmark(1, bookId = 1, progression = 0.2, createdAt = 1))
        loadedViewModel(*all).onTabSelected(NotebookTab.NOTES)

        val restored = loadedViewModel(*all).uiState.value

        assertEquals(NotebookTab.NOTES, restored.tab)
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

        // The bookmarks tab, which has no highlights.
        assertEquals(listOf(2L), viewModel.uiState.value.exportedBookmarks.map { it.id })
        assertTrue(viewModel.uiState.value.selectedHighlights.isEmpty())

        viewModel.onTabSelected(NotebookTab.HIGHLIGHTS)
        assertTrue(viewModel.uiState.value.exportedBookmarks.isEmpty())
        assertEquals(2, viewModel.uiState.value.selectedHighlights.size)
        assertTrue(viewModel.uiState.value.hasNotesToExport)

        viewModel.onTabSelected(NotebookTab.NOTES)
        assertEquals(listOf(2L), viewModel.uiState.value.exportedBookmarks.map { it.id })
        assertEquals(listOf("Noted passage"), viewModel.uiState.value.selectedHighlights.map { it.text })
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
    fun `a book with only highlights is listed on the highlights tab, and its page shows them`() = runTest {
        val viewModel = loadedViewModel(bookmark(1, bookId = 1, progression = 0.8, createdAt = 10))
        markPassage(1, 0.2, "A passage")
        markPassage(2, 0.5, "Another")

        assertEquals(listOf(emma), viewModel.uiState.value.books.map { it.book })

        viewModel.onTabSelected(NotebookTab.HIGHLIGHTS)
        assertEquals(setOf(emma, dracula), viewModel.uiState.value.books.map { it.book }.toSet())

        viewModel.onBookSelected(2)
        assertEquals(listOf("Another"), viewModel.uiState.value.selectedHighlights.map { it.text })
        assertTrue(viewModel.uiState.value.selectedBookmarks.isEmpty())
        // A book chosen on one tab has nothing on another, which the page says; it stays chosen.
        viewModel.onTabSelected(NotebookTab.BOOKMARKS)
        assertEquals(dracula, viewModel.uiState.value.selectedBook)
        assertTrue(viewModel.uiState.value.selectedBookmarks.isEmpty())
    }

    @Test
    fun `a deleted highlight can be undone`() = runTest {
        val viewModel = loadedViewModel()
        markPassage(1, 0.2, "A passage")
        viewModel.onTabSelected(NotebookTab.HIGHLIGHTS)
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
