package com.mowtiie.spinebound.ui.reader

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Waits shorter than this show nothing.
private const val LOADING_DELAY_MILLIS = 200L

private val PAGE_MARGIN = 16.dp

// The page colors of Readium's light and dark themes, for the margins around the navigator.
private val LIGHT_PAGE = Color(0xFFFFFFFF)
private val DARK_PAGE = Color(0xFF000000)

@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    actions: ReaderActions,
    page: @Composable () -> Unit,
    isDarkPage: Boolean,
    modifier: Modifier = Modifier
) {
    val useSidePanel = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val snackbarHostState = remember { SnackbarHostState() }
    LocateResultSnackbar(uiState.locateResult, snackbarHostState, actions.onLocateResultShown)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDarkPage) DARK_PAGE else LIGHT_PAGE)
    ) {
        when (uiState.status) {
            ReaderStatus.LOADING -> Loading(Modifier.align(Alignment.Center))

            ReaderStatus.MISSING -> Problem(R.string.details_missing, actions.onBackClick, actions.onLocateClick)

            ReaderStatus.UNREADABLE -> Problem(R.string.details_locate_failed, actions.onBackClick)

            ReaderStatus.GONE -> Unit

            ReaderStatus.READING -> {
                // Padded for the cutout only. The system bars lie over the page when shown: making room for them
                // would reflow the text, and Android 10 does not report their size reliably while hidden.
                Box(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(vertical = PAGE_MARGIN)
                ) { page() }
                if (!uiState.areControlsVisible) FaintProgress(uiState.progression, isDarkPage)
                Controls(uiState, actions)
                ContentsSheet(
                    isOpen = uiState.isContentsOpen,
                    useSidePanel = useSidePanel,
                    contents = uiState.contents,
                    currentChapter = uiState.currentChapter,
                    onChapterSelected = actions.onChapterSelected,
                    onDismiss = actions.onContentsDismiss
                )
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
private fun BoxScope.FaintProgress(progression: Float, isDarkPage: Boolean) {
    Text(
        text = stringResource(R.string.library_progress_percent, (progression * 100).roundToInt()),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = 16.dp),
        style = MaterialTheme.typography.labelSmall,
        color = (if (isDarkPage) LIGHT_PAGE else DARK_PAGE).copy(alpha = 0.5f)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxScope.Controls(uiState: ReaderUiState, actions: ReaderActions) {
    AnimatedVisibility(
        visible = uiState.areControlsVisible,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it }
    ) {
        TopAppBar(
            title = { AppBarTitle(uiState.chapterTitle ?: uiState.bookTitle) },
            navigationIcon = {
                IconButton(onClick = actions.onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.navigate_back)
                    )
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (uiState.canJumpBack) {
            AssistChip(
                onClick = actions.onJumpBack,
                label = { Text(stringResource(R.string.reader_jump_back)) },
                // Opaque, because it floats over the text.
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.padding(bottom = if (uiState.areControlsVisible) 8.dp else 48.dp)
            )
        }
        AnimatedVisibility(
            visible = uiState.areControlsVisible,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            BottomControls(uiState, actions)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomControls(uiState: ReaderUiState, actions: ReaderActions) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val shown = uiState.sliderProgression ?: uiState.progression
            val percent = (shown * 100).roundToInt()
            val chapter = uiState.chapterTitle
            Text(
                text = if (chapter == null) {
                    stringResource(R.string.library_progress_percent, percent)
                } else {
                    stringResource(R.string.details_progress_chapter, percent, chapter)
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sliderDescription = stringResource(R.string.reader_position)
            val sliderState = rememberSliderState(value = shown)
            // Follows the page, except while the finger is moving it.
            LaunchedEffect(shown) { sliderState.value = shown }
            Slider(
                state = sliderState,
                onValueChange = {
                    sliderState.value = it
                    actions.onSliderMoved(it)
                },
                onValueChangeFinished = actions.onSliderReleased,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .semantics { contentDescription = sliderDescription }
            )
            // Standard colors would vanish into the panel behind it.
            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
            ) {
                IconButton(onClick = actions.onContentsClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.List,
                        contentDescription = stringResource(R.string.reader_contents)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Loading(modifier: Modifier = Modifier) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LOADING_DELAY_MILLIS)
        isVisible = true
    }
    if (isVisible) {
        val description = stringResource(R.string.reader_loading)
        LoadingIndicator(modifier.semantics { contentDescription = description })
    }
}

@Composable
private fun Problem(message: Int, onBackClick: () -> Unit, onLocateClick: (() -> Unit)? = null) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(message), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            onLocateClick?.let { TextButton(onClick = it) { Text(stringResource(R.string.details_locate)) } }
            TextButton(onClick = onBackClick) { Text(stringResource(R.string.navigate_back)) }
        }
    }
}

@Composable
private fun LocateResultSnackbar(result: RelocateResult?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(result) {
        if (result == null) return@LaunchedEffect
        val message = when (result) {
            RelocateResult.RELOCATED -> R.string.details_locate_done
            RelocateResult.ALREADY_IN_LIBRARY -> R.string.details_locate_duplicate
            RelocateResult.LIMIT_REACHED -> R.string.library_summary_limit
            RelocateResult.FAILED -> R.string.details_locate_failed
        }
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 900, heightDp = 600)
@Composable
private fun ReaderScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        ReaderScreen(
            uiState = ReaderUiState(
                status = ReaderStatus.READING,
                chapterTitle = "Chapter 7",
                progression = 0.42f,
                areControlsVisible = true,
                canJumpBack = true
            ),
            actions = ReaderActions(),
            page = {},
            isDarkPage = false
        )
    }
}
