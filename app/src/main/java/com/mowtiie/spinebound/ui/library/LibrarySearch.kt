package com.mowtiie.spinebound.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Book
import com.mowtiie.spinebound.ui.components.BookCover

// Full screen on compact windows, docked under the app bar on wider ones.
// The newer search views anchor to a collapsed search bar, and this app bar has a title and an icon instead.
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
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
    BackHandler(onBack = onClose)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            state = textFieldState,
            onSearch = {},
            expanded = true,
            onExpandedChange = { if (!it) onClose() },
            modifier = Modifier.focusRequester(focusRequester),
            placeholder = { Text(stringResource(R.string.library_search_hint)) },
            leadingIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.library_search_close)
                    )
                }
            },
            trailingIcon = if (textFieldState.text.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = { textFieldState.clearText() }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.library_search_clear)
                        )
                    }
                }
            }
        )
    }
    val content: @Composable () -> Unit = { SearchResults(results, onResultClick) }

    if (isDocked) {
        Box(modifier = modifier.fillMaxSize()) {
            // Tapping outside the docked view dismisses it.
            Box(Modifier.fillMaxSize().clickable(onClick = onClose))
            DockedSearchBar(
                inputField = inputField,
                expanded = true,
                onExpandedChange = { if (!it) onClose() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // In landscape the navigation bar can sit beside the content.
                    .windowInsetsPadding(
                        WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = horizontalMargin, vertical = 8.dp)
                    .width(400.dp)
            ) { content() }
        }
    } else {
        SearchBar(
            inputField = inputField,
            expanded = true,
            onExpandedChange = { if (!it) onClose() },
            modifier = modifier.fillMaxWidth()
        ) { content() }
    }
}

@Composable
private fun SearchResults(results: List<Book>, onResultClick: (Long) -> Unit) {
    if (results.isEmpty()) {
        Text(stringResource(R.string.library_search_no_results), modifier = Modifier.padding(16.dp))
        return
    }
    LazyColumn {
        items(results, key = { it.id }) { book ->
            ListItem(
                onClick = { onResultClick(book.id) },
                supportingContent = book.author?.let { author -> { Text(author) } },
                leadingContent = { BookCover(book.title, book.coverPath, Modifier.width(40.dp)) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                Text(book.title)
            }
        }
    }
}
