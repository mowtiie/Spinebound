@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.reader

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.data.readaloud.ReadAloudError
import com.mowtiie.spinebound.data.repository.RelocateResult
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.SidePanel
import com.mowtiie.spinebound.ui.components.SidePanelHeader
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.components.isAtLeastMedium
import com.mowtiie.spinebound.ui.theme.LocalProgressTrack
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

// Waits shorter than this show nothing.
private const val LOADING_DELAY_MILLIS = 200L

private const val JUMP_BACK_MILLIS = 10_000L

// As faint as small text can be and still reach 4.5:1 on every page color.
private const val FAINT_ALPHA = 0.6f

private val WARM_TINT = Color(0xFFFF8A00)

// Fully warm still leaves dark text well apart from a light page.
private const val WARM_MAX_ALPHA = 0.35f

@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    actions: ReaderActions,
    page: @Composable () -> Unit,
    pageTheme: PageTheme,
    modifier: Modifier = Modifier,
    pageMargin: Dp = ReaderValue.VERTICAL_MARGIN.default.dp,
    pageColor: Color = Color(pageTheme.pageColor),
    textColor: Color = Color(pageTheme.textColor)
) {
    val useSidePanel = isAtLeastMedium()
    val snackbarHostState = remember { SnackbarHostState() }
    LocateResultSnackbar(uiState.locateResult, snackbarHostState, actions.onLocateResultShown)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageColor)
    ) {
        when (uiState.status) {
            ReaderStatus.LOADING -> Loading(Modifier.align(Alignment.Center))

            ReaderStatus.MISSING -> Problem(R.string.details_missing, actions.onBackClick, actions.onLocateClick)

            ReaderStatus.UNREADABLE -> Problem(R.string.details_locate_failed, actions.onBackClick)

            ReaderStatus.GONE -> Unit

            ReaderStatus.READING -> Reading(
                uiState,
                actions,
                page,
                pageTheme,
                pageColor,
                textColor,
                pageMargin,
                useSidePanel
            )
        }
        if (uiState.status == ReaderStatus.READING && !uiState.isPageDrawn) Loading(Modifier.align(Alignment.Center))
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        // Over everything here, and takes no touches.
        if (uiState.status == ReaderStatus.READING && uiState.settings.warmth > 0f) {
            Box(Modifier.matchParentSize().background(WARM_TINT.copy(alpha = uiState.settings.warmth * WARM_MAX_ALPHA)))
        }
    }
}

// The display settings are a standard sheet, so the page stays visible and changes as they do.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Reading(
    uiState: ReaderUiState,
    actions: ReaderActions,
    page: @Composable () -> Unit,
    pageTheme: PageTheme,
    pageColor: Color,
    textColor: Color,
    pageMargin: Dp,
    useSidePanel: Boolean
) {
    // The sheet opens at half the screen, so the page stays in view, and can be dragged up to show every
    // setting at once.
    val scaffoldState = rememberBottomSheetScaffoldState(
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded)
        )
    )
    val sheetState = scaffoldState.bottomSheetState
    // A wide window has room for them beside the pages; a sheet would cover both.
    val isSettingsAtSide = isAtLeastExpanded()
    val currentIsAtSide by rememberUpdatedState(isSettingsAtSide)
    val halfScreen = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height / 2).toDp() }
    val currentOnDismiss by rememberUpdatedState(actions.onSettingsDismiss)
    val focusManager = LocalFocusManager.current
    LaunchedEffect(uiState.isSettingsOpen, isSettingsAtSide) {
        // The sheet stays composed while hidden: leaving its fields is what applies a typed value.
        if (!uiState.isSettingsOpen) focusManager.clearFocus()
        if (uiState.isSettingsOpen && !isSettingsAtSide) sheetState.partialExpand() else sheetState.hide()
    }
    // Dragging the sheet away closes it.
    LaunchedEffect(sheetState) {
        snapshotFlow { sheetState.currentValue }
            .drop(1)
            // Put away because the window grew is not closed.
            .filter { it == SheetValue.Hidden && !currentIsAtSide }
            .collect { currentOnDismiss() }
    }
    BackHandler(enabled = uiState.isSettingsOpen, onBack = actions.onSettingsDismiss)
    PublisherStylesNotice(uiState.showPublisherStylesNotice, scaffoldState.snackbarHostState, actions.onNoticeShown)
    LookNoticeSnackbar(uiState.lookNotice, scaffoldState.snackbarHostState, actions)
    Notice(
        uiState.showLongChaptersNotice,
        R.string.reader_long_chapters_scrolling,
        scaffoldState.snackbarHostState,
        actions.onLongChaptersNoticeShown
    )
    // Shown above the bottom controls, which would cover one at the foot of the screen.
    val autoScrollNoticeState = remember { SnackbarHostState() }
    AutoScrollNotice(uiState.showAutoScrollNotice, autoScrollNoticeState, actions)
    ReadAloudErrorNotice(uiState.speech?.error, autoScrollNoticeState, actions)
    JumpBackTimeout(uiState, actions.onJumpBackExpired)

    var isWheelTouched by remember { mutableStateOf(false) }
    val onWheelTouched = remember { { touched: Boolean -> isWheelTouched = touched } }
    val scope = rememberCoroutineScope()
    val expandSheet = remember { { scope.launch { if (!currentIsAtSide) sheetState.expand() }.let { } } }
    val displaySettings: @Composable (Float) -> Unit = { heightFraction ->
        CompositionLocalProvider(
            LocalWheelTouch provides onWheelTouched,
            LocalExpandSheet provides expandSheet
        ) {
            DisplaySettings(
                settings = uiState.settings,
                textColor = textColor.toArgb(),
                pageColor = pageColor.toArgb(),
                status = StatusReading(
                    uiState.chapterTitle ?: uiState.bookTitle,
                    uiState.chapterPage,
                    uiState.progression
                ),
                actions = actions.display,
                heightFraction = heightFraction
            )
        }
    }
    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = halfScreen,
        sheetContent = { if (!isSettingsAtSide) displaySettings(SHEET_HEIGHT) },
        sheetSwipeEnabled = !isWheelTouched,
        // The app's own surface, not the page's color, so the sheet stands apart from the page in every theme.
        sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        sheetShadowElevation = 8.dp,
        containerColor = pageColor
    ) {
        // The scaffold's padding is ignored: the page must not move when the sheet does.
        Box(Modifier.fillMaxSize()) {
            var topBarHeight by remember { mutableIntStateOf(0) }
            var bottomBarHeight by remember { mutableIntStateOf(0) }
            // Padded for the cutout only. The system bars lie over the page when shown: making room for them
            // would reflow the text, and Android 10 does not report their size reliably while hidden.
            // With a screen reader the controls stay, so the page is laid out between them instead.
            val hasStatusBar = uiState.settings.statusBar && !uiState.isScreenReaderOn
            val pagePadding = if (uiState.isScreenReaderOn) {
                with(LocalDensity.current) {
                    Modifier
                        .padding(top = topBarHeight.toDp(), bottom = bottomBarHeight.toDp())
                        // The bars stay shown too, and in landscape the navigation bar can be at the side.
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Horizontal)
                        )
                }
            } else {
                Modifier
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(top = pageMargin, bottom = pageMargin + if (hasStatusBar) statusBarHeight() else 0.dp)
            }
            Box(Modifier.fillMaxSize().then(pagePadding)) { page() }
            if (hasStatusBar) {
                StatusBar(
                    items = uiState.settings.statusItems,
                    chapterTitle = uiState.chapterTitle ?: uiState.bookTitle,
                    chapterPage = uiState.chapterPage,
                    progression = uiState.progression,
                    color = faintInk(pageColor, textColor),
                    modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.displayCutout),
                    onHeld = actions.onStatusBarHeld
                )
            }
            uiState.brightnessDrag?.let { BrightnessLevel(it) }
            uiState.autoScroll?.takeIf { !uiState.showsControls }?.let {
                AutoScrollBar(
                    state = it,
                    speed = uiState.autoScrollSpeed,
                    actions = actions,
                    pageTaps = uiState.pageTaps,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = statusBarHeight() + 16.dp)
                )
            }
            // For what floats over the page from below to keep clear of.
            var speechBarHeight by remember { mutableIntStateOf(0) }
            uiState.speech?.takeIf { uiState.isReadingAloud && !uiState.showsControls }?.let {
                ReadAloudBar(
                    speech = it,
                    isFollowing = uiState.isFollowingSpeech,
                    actions = actions,
                    pageTaps = uiState.pageTaps,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = statusBarHeight() + 16.dp)
                        .onSizeChanged { speechBarHeight = it.height }
                )
            }
            Controls(
                uiState = uiState,
                actions = actions,
                pageTheme = pageTheme,
                noticeState = autoScrollNoticeState,
                speechBarHeight = speechBarHeight,
                onTopBarHeight = { topBarHeight = it },
                onBottomBarHeight = { bottomBarHeight = it }
            )
            SidePanel(
                isOpen = uiState.isSettingsOpen && isSettingsAtSide,
                onDismiss = actions.onSettingsDismiss,
                closeLabel = stringResource(R.string.close),
                hasScrim = false,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                elevation = 8.dp
            ) {
                Column {
                    SidePanelHeader(stringResource(R.string.reader_display_settings), actions.onSettingsDismiss)
                    displaySettings(1f)
                }
            }
            ContentsSheet(uiState, actions, useSidePanel)
            if (uiState.isVoiceSettingsOpen && uiState.isReadingAloud) VoiceSettingsSheet(uiState, actions)
            uiState.openHighlightId
                ?.let { id -> uiState.highlights.firstOrNull { it.id == id } }
                ?.let { HighlightSheet(it, uiState, actions) }
            if (uiState.isBookmarkNoteOpen) {
                BookmarkNoteDialog(
                    actions.onBookmarkNoteSave,
                    actions.onBookmarkNoteDismiss
                )
            }
            // A new search starts at the top; reopening one returns to where it was.
            val searchListState = rememberSaveable(uiState.search.number, saver = LazyListState.Saver) {
                LazyListState()
            }
            if (uiState.search.isOpen) SearchOverlay(uiState.search, searchListState, useSidePanel, actions)
        }
    }
}

// "Jump back" is offered for a while and then goes. The time starts once a slider drag has ended, and is
// longer for people who have asked Android for more time to act.
@Composable
private fun JumpBackTimeout(uiState: ReaderUiState, onExpired: () -> Unit) {
    val accessibility = LocalAccessibilityManager.current
    val currentOnExpired by rememberUpdatedState(onExpired)
    val isDragging = uiState.sliderProgression != null
    LaunchedEffect(uiState.canJumpBack, uiState.jumpCount, isDragging) {
        if (!uiState.canJumpBack || isDragging) return@LaunchedEffect
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = JUMP_BACK_MILLIS,
            containsText = true,
            containsControls = true
        )
        delay(timeout ?: JUMP_BACK_MILLIS)
        currentOnExpired()
    }
}

@Composable
private fun PublisherStylesNotice(isDue: Boolean, hostState: SnackbarHostState, onShown: () -> Unit) =
    Notice(isDue, R.string.display_publisher_styles_off, hostState, onShown)

@Composable
private fun Notice(isDue: Boolean, @StringRes message: Int, hostState: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(isDue) {
        if (!isDue) return@LaunchedEffect
        hostState.showSnackbar(resources.getString(message))
        currentOnShown()
    }
}

@Composable
private fun AutoScrollNotice(isDue: Boolean, hostState: SnackbarHostState, actions: ReaderActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(isDue) {
        if (!isDue) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = resources.getString(R.string.auto_scroll_needs_scroll),
            actionLabel = resources.getString(R.string.auto_scroll_switch),
            duration = SnackbarDuration.Long
        )
        currentActions.onAutoScrollNoticeShown()
        if (result == SnackbarResult.ActionPerformed) currentActions.onAutoScrollModeAccepted()
    }
}

@Composable
private fun ReadAloudErrorNotice(error: ReadAloudError?, hostState: SnackbarHostState, actions: ReaderActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(error) {
        if (error == null) return@LaunchedEffect
        val message = when (error) {
            ReadAloudError.NOT_SUPPORTED -> R.string.read_aloud_not_supported
            ReadAloudError.NO_ENGINE -> R.string.read_aloud_no_engine
            ReadAloudError.VOICE_MISSING -> R.string.read_aloud_voice_missing
            ReadAloudError.FAILED -> R.string.read_aloud_failed
        }
        val result = hostState.showSnackbar(
            message = resources.getString(message),
            actionLabel = resources.getString(R.string.read_aloud_install)
                .takeIf { error == ReadAloudError.VOICE_MISSING },
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) currentActions.onInstallVoiceClick()
        currentActions.onReadAloudErrorShown()
    }
}

@Composable
private fun LookNoticeSnackbar(notice: LookNotice?, hostState: SnackbarHostState, actions: ReaderActions) {
    val resources = LocalResources.current
    val currentActions by rememberUpdatedState(actions)
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        val message = when (notice) {
            is LookNotice.Applied -> resources.getString(R.string.display_look_applied)
            is LookNotice.Deleted -> resources.getString(R.string.display_look_deleted, notice.look.name)
        }
        val result = hostState.showSnackbar(
            message = message,
            actionLabel = resources.getString(R.string.library_undo),
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            currentActions.onLookNoticeUndo()
        } else {
            currentActions.onLookNoticeShown()
        }
    }
}

// Faded, unless that would be too faint to read on these colors.
internal fun faintInk(pageColor: Color, textColor: Color): Color {
    val ink = if (isDark(pageColor.toArgb())) Color.White else Color.Black
    val faded = blend(ink.toArgb(), pageColor.toArgb(), FAINT_ALPHA)
    return if (contrast(faded, pageColor.toArgb()) >= READABLE_CONTRAST) Color(faded) else textColor
}

// Shown while the left edge is being swiped.
@Composable
private fun BoxScope.BrightnessLevel(brightness: Float) {
    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.align(Alignment.Center)
    ) {
        Text(
            text = stringResource(R.string.reader_brightness_level, (brightness * 100).roundToInt()),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxScope.Controls(
    uiState: ReaderUiState,
    actions: ReaderActions,
    pageTheme: PageTheme,
    noticeState: SnackbarHostState,
    speechBarHeight: Int,
    onTopBarHeight: (Int) -> Unit,
    onBottomBarHeight: (Int) -> Unit
) {
    AnimatedVisibility(
        visible = uiState.showsControls,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it }
    ) {
        TopAppBar(
            modifier = Modifier.onSizeChanged { onTopBarHeight(it.height) },
            title = { AppBarTitle(uiState.chapterTitle ?: uiState.bookTitle) },
            navigationIcon = {
                TooltipIconButton(
                    R.drawable.ic_arrow_back,
                    stringResource(R.string.navigate_back),
                    onClick = actions.onBackClick
                )
            }
        )
    }

    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // While the list is open it shows its own.
        if (!uiState.isContentsOpen) RemovalSnackbar(uiState.removedBookmarks, actions)
        if (!uiState.isContentsOpen) HighlightNoticeSnackbar(uiState.highlightNotice, actions)
        SnackbarHost(noticeState)
        if (uiState.canJumpBack) {
            AssistChip(
                onClick = actions.onJumpBack,
                label = { Text(stringResource(R.string.reader_jump_back)) },
                // Opaque, because it floats over the text.
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.padding(bottom = if (uiState.showsControls) 8.dp else 48.dp)
            )
        }
        AnimatedVisibility(
            visible = uiState.showsControls,
            modifier = Modifier.onSizeChanged { onBottomBarHeight(it.height) },
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            BottomControls(uiState, actions, pageTheme)
        }
        if (uiState.isReadingAloud && !uiState.showsControls) {
            val barHeight = with(LocalDensity.current) { speechBarHeight.toDp() }
            Spacer(Modifier.navigationBarsPadding().height(barHeight + statusBarHeight() + 16.dp))
        }
    }
}

@Composable
private fun BottomControls(uiState: ReaderUiState, actions: ReaderActions, pageTheme: PageTheme) {
    // With a screen reader the page lies above these, and on a short window there would be hardly any of it.
    val isCompact = uiState.isScreenReaderOn && !currentWindowAdaptiveInfoV2().windowSizeClass
        .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                // Narrow, so that six toolbar buttons keep their full size on a 320dp window.
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isCompact) {
                // One row, without the slider.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    PageButton(uiState, forward = false, actions.onPageButtonClick)
                    ReaderToolbar(uiState, actions, pageTheme)
                    PageButton(uiState, forward = true, actions.onPageButtonClick)
                }
            } else if (!uiState.isScreenReaderOn && isAtLeastExpanded()) {
                // One row leaves the page more of a wide window's height.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        PositionSlider(uiState, actions)
                    }
                    ReaderToolbar(uiState, actions, pageTheme)
                }
            } else {
                PositionSlider(uiState, actions)
                if (uiState.isScreenReaderOn) PageButtons(uiState, actions.onPageButtonClick)
                ReaderToolbar(uiState, actions, pageTheme, Modifier.widthIn(max = 600.dp).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ColumnScope.PositionSlider(uiState: ReaderUiState, actions: ReaderActions) {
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
        modifier = Modifier.padding(horizontal = 8.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    val sliderDescription = stringResource(R.string.reader_position)
    val sliderState = rememberSliderState(value = shown)
    // Follows the page, except while the finger is moving it.
    LaunchedEffect(shown) { sliderState.value = shown }
    Slider(
        colors = SliderDefaults.colors(
            activeTickColor = LocalProgressTrack.current,
            inactiveTrackColor = LocalProgressTrack.current
        ),
        state = sliderState,
        onValueChange = {
            sliderState.value = it
            actions.onSliderMoved(it)
        },
        onValueChangeFinished = actions.onSliderReleased,
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .widthIn(max = 600.dp)
            .semantics { contentDescription = sliderDescription }
    )
}

// A screen reader cannot use the tap zones or swipe the page reliably, so turning gets its own buttons.
@Composable
private fun PageButtons(uiState: ReaderUiState, onClick: (Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        PageButton(uiState, forward = false, onClick)
        PageButton(uiState, forward = true, onClick)
    }
}

@Composable
private fun PageButton(uiState: ReaderUiState, forward: Boolean, onClick: (Boolean) -> Unit) {
    // A scrolled book moves a whole chapter at a time.
    val isScrolling = uiState.settings.readingMode == ReadingMode.SCROLL && !uiState.isFixedLayout
    val label = when {
        isScrolling -> if (forward) R.string.reader_next_chapter else R.string.reader_previous_chapter
        else -> if (forward) R.string.reader_next_page else R.string.reader_previous_page
    }
    FilledTonalButton(onClick = { onClick(forward) }, shapes = ButtonDefaults.shapes()) { Text(stringResource(label)) }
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

@Preview(name = "Screen reader")
@Preview(name = "Screen reader, short", widthDp = 800, heightDp = 360)
@Composable
private fun ReaderScreenReaderPreview() {
    SpineboundTheme(dynamicColor = false) {
        ReaderScreen(
            uiState = ReaderUiState(
                status = ReaderStatus.READING,
                chapterTitle = "Chapter 7",
                progression = 0.42f,
                isScreenReaderOn = true
            ),
            actions = ReaderActions(),
            page = {},
            pageTheme = PageTheme.DAY
        )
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
            pageTheme = PageTheme.DAY
        )
    }
}
