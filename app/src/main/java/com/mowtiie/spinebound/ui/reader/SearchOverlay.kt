package com.mowtiie.spinebound.ui.reader

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.SearchHit
import com.mowtiie.spinebound.ui.components.SearchHint
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.searchBottomInset
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlinx.coroutines.delay

private const val PROGRESS_DELAY_MILLIS = 200L

// Full screen on compact windows, docked under the app bar on wider ones, like the library's search.
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchOverlay(
    search: SearchState,
    listState: LazyListState,
    isDocked: Boolean,
    actions: ReaderActions,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = actions.onSearchDismiss)
    val textFieldState = rememberTextFieldState(search.query)
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { currentActions.onSearchQueryChange(it) }
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Coming back to earlier results, the keyboard would only cover them.
    LaunchedEffect(Unit) { if (search.query.isEmpty()) focusRequester.requestFocus() }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            state = textFieldState,
            onSearch = {
                keyboard?.hide()
                actions.onSearchSubmit()
            },
            expanded = true,
            onExpandedChange = { if (!it) actions.onSearchDismiss() },
            modifier = Modifier.focusRequester(focusRequester),
            placeholder = { Text(stringResource(R.string.reader_search)) },
            leadingIcon = {
                TooltipIconButton(
                    R.drawable.ic_arrow_back,
                    stringResource(R.string.reader_search_close),
                    onClick = actions.onSearchDismiss
                )
            },
            trailingIcon = if (textFieldState.text.isEmpty()) {
                null
            } else {
                {
                    TooltipIconButton(
                        icon = R.drawable.ic_close,
                        label = stringResource(R.string.reader_search_clear),
                        onClick = {
                            textFieldState.clearText()
                            focusRequester.requestFocus()
                        }
                    )
                }
            }
        )
    }
    val bottomInset = searchBottomInset(isDocked)
    val content: @Composable () -> Unit = {
        when (search.content) {
            SearchContent.PROMPT -> Prompt(R.string.reader_search_prompt_body)

            SearchContent.TOO_SHORT -> Prompt(R.string.reader_search_prompt_more)

            SearchContent.NO_RESULTS -> SearchHint(
                stringResource(R.string.reader_search_no_results),
                stringResource(R.string.reader_search_no_results_body),
                Modifier.fillMaxSize().imePadding().announced()
            )

            SearchContent.FAILED -> Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.reader_search_failed),
                    modifier = Modifier.padding(horizontal = 32.dp).announced(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }

            SearchContent.PENDING, SearchContent.RESULTS ->
                SearchResults(search, listState, bottomInset, isDocked, actions.onSearchResultSelect)
        }
    }

    if (isDocked) {
        Box(modifier = modifier.fillMaxSize()) {
            // Tapping outside the docked view dismisses it.
            val close = stringResource(R.string.reader_search_close)
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(onClick = actions.onSearchDismiss)
                    .semantics { contentDescription = close }
            )
            DockedSearchBar(
                inputField = inputField,
                expanded = true,
                onExpandedChange = { if (!it) actions.onSearchDismiss() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // In landscape the navigation bar can sit beside the content.
                    .windowInsetsPadding(
                        WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .width(400.dp)
                    // Shrinks the panel while the keyboard is up, which in landscape would cover most of it.
                    .imePadding()
            ) { content() }
        }
    } else {
        SearchBar(
            inputField = inputField,
            colors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            expanded = true,
            onExpandedChange = { if (!it) actions.onSearchDismiss() },
            modifier = modifier.fillMaxWidth()
        ) { content() }
    }
}

// Centered above the keyboard.
@Composable
private fun Prompt(@StringRes body: Int) = SearchHint(
    stringResource(R.string.reader_search_prompt_title),
    stringResource(body),
    Modifier.fillMaxSize().imePadding()
)

// Read out by a screen reader when it appears.
private fun Modifier.announced() = semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchResults(
    search: SearchState,
    listState: LazyListState,
    bottomInset: Dp,
    isDocked: Boolean,
    onSelected: (SearchHit) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        // A quick search shows nothing, rather than a bar that only flashes.
        val isSlow by produceState(false, search.isSearching, search.number) {
            value = false
            if (!search.isSearching) return@produceState
            delay(PROGRESS_DELAY_MILLIS)
            value = true
        }
        if (isSlow) LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = LocalProgressTrack.current)
        val message = when {
            search.hasFailed -> stringResource(R.string.reader_search_failed)
            search.count == 0 -> null
            search.isCapped -> stringResource(R.string.reader_search_capped, search.count)
            else -> pluralStringResource(R.plurals.reader_search_count, search.count, search.count)
        }
        message?.let {
            Text(
                text = it,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            search.groups.forEach { group ->
                group.title?.let { title ->
                    item {
                        Text(
                            text = title,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                itemsIndexed(group.hits) { index, hit ->
                    ListItem(
                        onClick = { onSelected(hit) },
                        shapes = ListItemDefaults.segmentedShapes(index, group.hits.size),
                        colors = ListItemDefaults.segmentedColors(
                            // A step stronger on the full screen, where the lower one hardly shows.
                            containerColor = if (isDocked) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        )
                    ) {
                        Snippet(hit)
                    }
                }
            }
        }
    }
}

@Composable
private fun Snippet(hit: SearchHit) {
    val marked = SpanStyle(
        fontWeight = FontWeight.Bold,
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer
    )
    Text(
        text = buildAnnotatedString {
            append(hit.before.trimStart())
            withStyle(marked) { append(hit.match) }
            append(hit.after.trimEnd())
        },
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis
    )
}

@Preview(name = "Prompt")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SearchPromptPreview() {
    SpineboundTheme(dynamicColor = false) {
        SearchOverlay(SearchState(isOpen = true), LazyListState(), isDocked = false, ReaderActions())
    }
}

@Preview(name = "Docked", widthDp = 360, heightDp = 600)
@Composable
private fun SearchDockedPreview() {
    SpineboundTheme(dynamicColor = false) {
        SearchOverlay(SearchState(isOpen = true), LazyListState(), isDocked = true, ReaderActions())
    }
}

@Preview(name = "No results")
@Composable
private fun SearchNoResultsPreview() {
    SpineboundTheme(dynamicColor = false) {
        SearchOverlay(SearchState(isOpen = true, query = "xyz", isDone = true), LazyListState(), false, ReaderActions())
    }
}
