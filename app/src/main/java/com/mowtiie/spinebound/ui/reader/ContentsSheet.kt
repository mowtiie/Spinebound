package com.mowtiie.spinebound.ui.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.TocEntry

// A bottom sheet that opens at half height on compact windows; a side panel on wider ones.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContentsSheet(
    isOpen: Boolean,
    useSidePanel: Boolean,
    contents: List<TocEntry>,
    currentChapter: Int?,
    onChapterSelected: (TocEntry) -> Unit,
    onDismiss: () -> Unit
) {
    if (useSidePanel) {
        SidePanel(isOpen, onDismiss) { ContentsList(contents, currentChapter, onChapterSelected) }
    } else if (isOpen) {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            ContentsList(contents, currentChapter, onChapterSelected)
        }
    }
}

// Material 3 for Compose has no side sheet, so this builds one.
@Composable
private fun SidePanel(isOpen: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(enabled = isOpen, onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.reader_contents_close),
                        onClick = onDismiss
                    )
            )
        }
        AnimatedVisibility(
            visible = isOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 400.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large
            ) {
                Box(Modifier.safeDrawingPadding()) { content() }
            }
        }
    }
}

@Composable
private fun ContentsList(contents: List<TocEntry>, currentChapter: Int?, onChapterSelected: (TocEntry) -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.reader_contents),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
        )
        if (contents.isEmpty()) {
            Text(stringResource(R.string.reader_contents_empty), Modifier.padding(24.dp))
            return@Column
        }
        // Starts at the current chapter, with the one before it still in view.
        val listState = rememberLazyListState(((currentChapter ?: 0) - 1).coerceAtLeast(0))
        LazyColumn(state = listState) {
            itemsIndexed(contents) { index, entry ->
                ListItem(
                    selected = index == currentChapter,
                    onClick = { onChapterSelected(entry) },
                    modifier = Modifier.padding(start = (entry.depth * 16).dp),
                    colors = ListItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Text(entry.title)
                }
            }
        }
    }
}
