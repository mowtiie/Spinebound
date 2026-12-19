package com.mowtiie.spinebound.ui.library

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.ui.components.BookSearchResults
import com.mowtiie.spinebound.ui.components.SearchHint
import com.mowtiie.spinebound.ui.components.SearchPanel

@Composable
internal fun LibrarySearch(
    textFieldState: TextFieldState,
    results: List<Book>,
    isDocked: Boolean,
    horizontalMargin: Dp,
    onResultClick: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    SearchPanel(
        textFieldState = textFieldState,
        placeholder = stringResource(R.string.library_search_hint),
        isDocked = isDocked,
        horizontalMargin = horizontalMargin,
        hint = {
            SearchHint(
                title = stringResource(R.string.library_search_empty_title),
                body = stringResource(R.string.library_search_empty_hint),
                modifier = it
            )
        },
        onClose = onClose,
        modifier = modifier
    ) { bottomInset -> BookSearchResults(results, bottomInset, onResultClick) }
}
