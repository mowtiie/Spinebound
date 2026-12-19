package com.mowtiie.spinebound.ui.edit

import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.domain.model.CoverChange
import com.mowtiie.spinebound.domain.model.CoverProvider

enum class SaveFailure { COVER, OTHER }

enum class FindFailure { NOT_FOUND, UNREACHABLE, LINK }

data class EditBookUiState(
    val isLoading: Boolean = true,
    val book: Book? = null,
    val form: EditForm = EditForm(),
    // What the form held when it opened, to tell what was changed since.
    val initial: EditForm = EditForm(),
    // What the book itself says, which a field and Restore all go back to.
    val original: EditForm = EditForm(),
    val coverChange: CoverChange = CoverChange.Keep,
    val isSaving: Boolean = false,
    val isConfirmingDiscard: Boolean = false,
    // Said once, in a snackbar.
    val saveFailure: SaveFailure? = null,
    val isSaved: Boolean = false,
    val isFindingCover: Boolean = false,
    // Said once, in a snackbar; the provider is the one that was asked, for the words.
    val findFailure: FindFailure? = null,
    val findProvider: CoverProvider? = null
) {
    // The book was removed while it was being edited, so there is nothing left to edit.
    val isGone: Boolean get() = !isLoading && book == null

    val hasChanges: Boolean
        get() = coverChange != CoverChange.Keep || form.normalized() != initial.normalized()

    val canSave: Boolean get() = !isSaving && hasChanges && form.isValid

    // Whether the cover on show is one the reader chose, so that the book's own can be put back.
    val isCoverEdited: Boolean
        get() = when (coverChange) {
            CoverChange.Keep -> book?.hasCustomCover == true
            CoverChange.Restore -> false
            is CoverChange.Replace -> true
        }

    // A cover is looked for by the title, the ISBN and the author, which a provider asked is told, and nothing else.
    val canFindCover: Boolean get() = !isFindingCover && form.title.isNotBlank() && !form.hasIsbnError

    val canRestoreAll: Boolean get() = isCoverEdited || form.normalized() != original.normalized()

    // A picture just chosen, still to be saved. Shown as it is, and not as a file of the library's.
    val pickedCover: String? get() = (coverChange as? CoverChange.Replace)?.source

    // The library's file for the cover on show, when no picture has just been chosen.
    val coverPath: String?
        get() = if (coverChange == CoverChange.Restore) book?.bookCoverPath else book?.coverPath
}
