package com.mowtiie.spinebound.ui.reader

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.view.KeyEvent
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.compose.AndroidFragment
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_DP_PER_STEP
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.ui.components.rememberTouchExploration
import kotlinx.coroutines.delay
import org.readium.navigator.media.tts.android.AndroidTtsEngine
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

private const val LARGE_SCREEN_DP = 600

private const val SETTLE_MILLIS = 300L

@OptIn(ExperimentalReadiumApi::class)
@Composable
fun ReaderRoute(
    onBackClick: () -> Unit,
    onInfoClick: () -> Unit,
    onReaderControlsClick: () -> Unit,
    onCustomizeToolbarClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isAppDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val windowSize = LocalWindowInfo.current.containerSize
    val isWideLandscape = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) && windowSize.width > windowSize.height
    val isScreenReaderOn = rememberTouchExploration()
    LaunchedEffect(isScreenReaderOn) { viewModel.onScreenReaderChanged(isScreenReaderOn) }
    val appearance =
        readerAppearance(uiState.settings, isAppDark, isWideLandscape, uiState.isFixedLayout, isScreenReaderOn)
    var host by remember { mutableStateOf<ReaderHostFragment?>(null) }
    val isPageDark by rememberUpdatedState(appearance.theme == PageTheme.NIGHT)
    val context = LocalContext.current
    val callbacks = remember(viewModel, context) {
        object : ReaderHostFragment.Callbacks {
            override fun onPositionChanged(locator: Locator, byUser: Boolean) =
                viewModel.onPositionChanged(locator, byUser)

            override fun onPageTapped(x: Float, y: Float, isRightToLeft: Boolean) =
                viewModel.onPageTapped(x, y, isRightToLeft, isPageDark)

            override fun onPageSwiped(up: Boolean) = viewModel.onPageSwiped(up, isPageDark)

            override fun onReadAloudFrom(locator: Locator) = viewModel.onReadAloudFrom(locator)

            override fun onPageDragged() = viewModel.stopFollowingSpeech()

            override fun onAutoScrollTouched() = viewModel.onAutoScrollPaused()

            override fun onAutoScrollEnded() = viewModel.stopAutoScroll()

            override fun onEndChanged(atEnd: Boolean) = viewModel.onEndChanged(atEnd)

            override fun onPageShown(page: ShownPage) = viewModel.onPageShown(page)

            override fun onPageDrawnChanged(isDrawn: Boolean) = viewModel.onPageDrawnChanged(isDrawn)

            override fun onHighlightRequested(locator: Locator, text: String, withNote: Boolean) =
                viewModel.onHighlightRequested(locator, text, withNote)

            override fun onHighlightTapped(id: Long) = viewModel.onHighlightTapped(id)

            override fun onBrightnessDragged(change: Float) =
                viewModel.onBrightnessDragged(change, systemBrightness(context))

            override fun onBrightnessDragEnded() = viewModel.onBrightnessDragEnded()
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onFileLocated(it.toString()) }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onStop() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(uiState.status) {
        if (uiState.status == ReaderStatus.GONE) lifecycle.withResumed { onBackClick() }
    }
    // AndroidFragment's update block runs only once, so later session or theme changes are passed on here.
    LaunchedEffect(host, uiState.sessionId, appearance) {
        val sessionId = uiState.sessionId ?: return@LaunchedEffect
        host?.show(sessionId, appearance)
    }
    LaunchedEffect(host, uiState.settings.brightnessSwipe, isScreenReaderOn) {
        host?.isBrightnessSwipeEnabled = uiState.settings.brightnessSwipe && !isScreenReaderOn
    }
    LaunchedEffect(host, uiState.command) {
        val command = uiState.command ?: return@LaunchedEffect
        if (host?.execute(command) == true) viewModel.onCommandHandled(command.id)
    }
    // Also after a rotation, which brings a new navigator.
    val highlightColor = MaterialTheme.colorScheme.tertiary.toArgb()
    LaunchedEffect(host, uiState.highlight, appearance, highlightColor) {
        host?.highlight(uiState.highlight, highlightColor)
    }
    // The passages marked, drawn on the page in their colors; again for each new navigator and each theme.
    LaunchedEffect(host, uiState.highlights, appearance) {
        val noteTint = noteMarkTint(appearance)
        host?.setHighlights(
            uiState.highlights.map {
                HighlightMark(it.id, it.locator, it.color.tint(), it.style, noteTint.takeIf { _ -> it.note != null })
            }
        )
    }
    LaunchedEffect(host, uiState.canReadAloud) { host?.canReadAloud = uiState.canReadAloud }
    val spokenColor = MaterialTheme.colorScheme.primary.toArgb()
    val sentence = uiState.speech?.sentence
    LaunchedEffect(host, sentence, uiState.isFollowingSpeech, appearance, spokenColor) {
        host?.speak(sentence, spokenColor, uiState.isFollowingSpeech)
    }
    val isAutoScrolling = uiState.autoScroll?.isPaused == false && appearance.isScrolling
    // After the appearance, so that a change to scrolled pages is made before the scrolling starts.
    LaunchedEffect(host, uiState.sessionId, isAutoScrolling, uiState.autoScrollSpeed) {
        val speed = uiState.autoScrollSpeed * AUTO_SCROLL_DP_PER_STEP
        host?.setAutoScroll(speed.takeIf { isAutoScrolling })
    }
    ReaderWindowEffects(
        isImmersive = uiState.status == ReaderStatus.READING && !uiState.showsControls && !uiState.search.isOpen,
        keepScreenOn = uiState.status == ReaderStatus.READING && (uiState.keepScreenOn || isAutoScrolling),
        brightness = (uiState.brightnessDrag ?: uiState.settings.brightness)
            .takeIf { uiState.status == ReaderStatus.READING }
    )
    val onRotateClick = rotateAction()
    val hasSwipeAction = uiState.swipeUpAction != ReaderAction.NOTHING ||
        uiState.swipeDownAction != ReaderAction.NOTHING
    // Not on fixed-layout pages, where a finger moving down a zoomed page is looking around.
    val isPageSwipeEnabled = hasSwipeAction && !appearance.isScrolling && !uiState.isFixedLayout &&
        !uiState.isSettingsOpen && !isScreenReaderOn
    LaunchedEffect(host, isPageSwipeEnabled) { host?.isPageSwipeEnabled = isPageSwipeEnabled }
    // In scroll mode a "page turn" would skip a whole chapter, so those keys keep changing the volume.
    VolumeKeys(
        isEnabled = uiState.status == ReaderStatus.READING && !uiState.search.isOpen,
        takes = { isVolumeDown ->
            val action = if (isVolumeDown) uiState.volumeDownAction else uiState.volumeUpAction
            action != ReaderAction.NOTHING && !(appearance.isScrolling && action.isPageTurn)
        },
        onPress = { isVolumeDown, isRepeat -> viewModel.onVolumeKey(isVolumeDown, isRepeat, isPageDark) }
    )
    // Not while a panel is open: it may have a field being typed in.
    val hasKeyboard = uiState.status == ReaderStatus.READING && !uiState.search.isOpen &&
        !uiState.isContentsOpen && !uiState.isSettingsOpen && !uiState.isVoiceSettingsOpen
    KeyboardKeys(isEnabled = hasKeyboard) { event ->
        val key = readerKey(
            keyCode = event.keyCode,
            isCtrlPressed = event.isCtrlPressed,
            isShiftPressed = event.isShiftPressed,
            isRightToLeft = host?.isRightToLeft == true,
            // Scrolled pages scroll with these keys by themselves.
            canTurnPages = !appearance.isScrolling,
            areControlsShown = uiState.showsControls
        ) ?: return@KeyboardKeys false
        // The release is taken as well, so nothing else acts on it.
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (key) {
                ReaderKey.PREVIOUS_PAGE -> viewModel.onPageButtonClick(forward = false)
                ReaderKey.NEXT_PAGE -> viewModel.onPageButtonClick(forward = true)
                ReaderKey.SEARCH -> viewModel.onSearchClick()
            }
        }
        true
    }

    ReaderScreen(
        uiState = uiState,
        actions = ReaderActions(
            onBackClick = onBackClick,
            onInfoClick = onInfoClick,
            onCustomizeToolbarClick = onCustomizeToolbarClick,
            onStatusBarHeld = { viewModel.onStatusBarHeld(it, isPageDark) },
            onAutoScrollClick = viewModel::onAutoScrollToggled,
            onAutoScrollPlayPause = viewModel::onAutoScrollPlayPause,
            onAutoScrollSpeedChanged = viewModel::onAutoScrollSpeedChanged,
            onAutoScrollStop = viewModel::stopAutoScroll,
            onAutoScrollNoticeShown = viewModel::onAutoScrollNoticeShown,
            onAutoScrollModeAccepted = viewModel::onAutoScrollModeAccepted,
            onReadAloudClick = viewModel::onReadAloudClick,
            onReadAloudPlayPause = viewModel::onReadAloudPlayPause,
            onReadAloudPrevious = viewModel::onReadAloudPrevious,
            onReadAloudNext = viewModel::onReadAloudNext,
            onReadAloudStop = viewModel::stopReadAloud,
            onBackToSpeech = viewModel::onBackToSpeech,
            onVoiceSettingsClick = viewModel::onVoiceSettingsClick,
            onVoiceSettingsDismiss = viewModel::onVoiceSettingsDismissed,
            onReadAloudSpeedChange = viewModel::onReadAloudSpeedChanged,
            onReadAloudPitchChange = viewModel::onReadAloudPitchChanged,
            onReadAloudVoiceSelect = viewModel::onReadAloudVoiceSelected,
            onSleepTimerSelect = viewModel::onSleepTimerSelected,
            onInstallVoiceClick = { AndroidTtsEngine.requestInstallVoice(context) },
            onReadAloudErrorShown = viewModel::onReadAloudErrorShown,
            onRotateClick = onRotateClick,
            onPageButtonClick = viewModel::onPageButtonClick,
            onContentsClick = viewModel::onContentsClick,
            onContentsDismiss = viewModel::onContentsDismissed,
            onChapterSelected = viewModel::onChapterSelected,
            onSliderMoved = viewModel::onSliderMoved,
            onSliderReleased = viewModel::onSliderReleased,
            onJumpBack = viewModel::onJumpBack,
            onJumpBackExpired = viewModel::onJumpBackExpired,
            onLocateClick = { filePicker.launch(arrayOf("application/epub+zip")) },
            onLocateResultShown = viewModel::onLocateResultShown,
            onSettingsClick = viewModel::onSettingsClick,
            onSettingsDismiss = viewModel::onSettingsDismissed,
            onDayNightToggle = { viewModel.onDayNightToggled(appearance.theme == PageTheme.NIGHT) },
            onNoticeShown = viewModel::onNoticeShown,
            onLookNoticeUndo = viewModel::onLookNoticeUndone,
            onLookNoticeShown = viewModel::onLookNoticeShown,
            onLongChaptersNoticeShown = viewModel::onLongChaptersNoticeShown,
            onSearchClick = viewModel::onSearchClick,
            onSearchDismiss = viewModel::onSearchDismissed,
            onSearchQueryChange = viewModel::onSearchQueryChanged,
            onSearchSubmit = viewModel::onSearchSubmitted,
            onSearchResultSelect = viewModel::onSearchResultSelected,
            onBookmarkToggle = viewModel::onBookmarkToggled,
            onBookmarkNoteSave = viewModel::onBookmarkNoteSaved,
            onBookmarkNoteDismiss = viewModel::onBookmarkNoteDismissed,
            onContentsTabSelect = viewModel::onContentsTabSelected,
            onContentsQueryChange = viewModel::onContentsQueryChanged,
            onContentsOrderToggle = viewModel::onContentsOrderToggled,
            onBookmarkSelect = viewModel::onBookmarkSelected,
            onHighlightSelect = viewModel::onHighlightSelected,
            onBookmarkDelete = viewModel::onBookmarkDeleted,
            onRemovalUndo = viewModel::onRemovalUndone,
            onHighlightColorSelect = viewModel::onHighlightColorSelected,
            onHighlightStyleSelect = viewModel::onHighlightStyleSelected,
            onHighlightNoteChange = viewModel::onHighlightNoteChanged,
            onHighlightDelete = viewModel::onHighlightDeleted,
            onHighlightSheetDismiss = viewModel::onHighlightSheetDismissed,
            onHighlightNoteFocus = viewModel::onHighlightNoteFocused,
            onHighlightNoticeUndo = viewModel::onHighlightNoticeUndone,
            onHighlightNoticeDismiss = viewModel::onHighlightNoticeDismissed,
            onRemovalNoticeDismiss = viewModel::onRemovalNoticeDismissed,
            display = DisplayActions(
                onThemeSelected = viewModel::onThemeSelected,
                onReaderControlsClick = onReaderControlsClick,
                onBrightnessChanged = viewModel::onBrightnessChanged,
                onBrightnessSwipeChanged = viewModel::onBrightnessSwipeChanged,
                onWarmthChanged = viewModel::onWarmthChanged,
                onStatusBarChanged = viewModel::onStatusBarChanged,
                onStatusItemToggled = viewModel::onStatusItemToggled,
                onColorsChanged = viewModel::onColorsChanged,
                onLookApplied = viewModel::onLookApplied,
                onLookSaved = viewModel::onLookSaved,
                onLookRenamed = viewModel::onLookRenamed,
                onLookDeleted = viewModel::onLookDeleted,
                onFontSizeChanged = viewModel::onFontSizeChanged,
                onFontSelected = viewModel::onFontSelected,
                onValueChanged = viewModel::onValueChanged,
                onHyphenationChanged = viewModel::onHyphenationChanged,
                onAlignmentSelected = viewModel::onAlignmentSelected,
                onReadingModeSelected = viewModel::onReadingModeSelected,
                onPublisherStylesChanged = viewModel::onPublisherStylesChanged,
                onGroupReset = viewModel::onGroupReset,
                onReset = viewModel::onSettingsReset
            )
        ),
        page = {
            if (uiState.sessionId != null) {
                AndroidFragment<ReaderHostFragment>(modifier = Modifier.fillMaxSize()) { fragment ->
                    fragment.callbacks = callbacks
                    host = fragment
                }
            }
        },
        pageTheme = appearance.theme,
        pageMargin = appearance.verticalMargin.dp,
        pageColor = Color(appearance.pageColor),
        textColor = Color(appearance.textColor),
        modifier = modifier
    )
}

// Hides the system bars with the reader controls, and puts everything back on leaving.
@Composable
private fun ReaderWindowEffects(isImmersive: Boolean, keepScreenOn: Boolean, brightness: Float?) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }

    // A request made while the window is still settling, as just after a rotation, is lost, so it is repeated.
    // Older Android versions do not reliably report whether the bars are showing, so it cannot be conditional.
    val isFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(isImmersive, isFocused) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isImmersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            delay(SETTLE_MILLIS)
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(controller) {
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // Held by the reader's window only, so leaving it gives the screen back to the system.
    DisposableEffect(window, brightness) {
        window.setBrightness(brightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        onDispose { window.setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) }
    }
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
}

private fun Window.setBrightness(brightness: Float) {
    attributes = attributes.apply { screenBrightness = brightness }
}

// Turns the screen on its side and back, and holds it there while the reader is open. Null where the system would
// not listen.
@Composable
private fun rotateAction(): (() -> Unit)? {
    val activity = LocalActivity.current ?: return null
    val configuration = LocalConfiguration.current
    // From Android 16, large screens ignore what an app asks for.
    val isIgnored = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
        configuration.smallestScreenWidthDp >= LARGE_SCREEN_DP
    var requested by rememberSaveable { mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) }
    LaunchedEffect(activity, requested) { activity.requestedOrientation = requested }
    DisposableEffect(activity) {
        onDispose {
            // Not while the rotation itself is recreating the activity, which would turn it straight back.
            if (!activity.isChangingConfigurations) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    if (isIgnored) return null
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    return {
        requested = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}

@Composable
private fun KeyboardKeys(isEnabled: Boolean, onKey: (KeyEvent) -> Boolean) {
    val host = LocalActivity.current as? ReaderKeyHost ?: return
    val currentOnKey by rememberUpdatedState(onKey)
    DisposableEffect(host, isEnabled) {
        if (isEnabled) host.keyboardHandler = { currentOnKey(it) }
        onDispose { host.keyboardHandler = null }
    }
}

@Composable
private fun VolumeKeys(isEnabled: Boolean, takes: (Boolean) -> Boolean, onPress: (Boolean, Boolean) -> Unit) {
    val host = LocalActivity.current as? ReaderKeyHost ?: return
    val currentTakes by rememberUpdatedState(takes)
    val currentOnPress by rememberUpdatedState(onPress)
    DisposableEffect(host, isEnabled) {
        if (isEnabled) {
            host.volumeKeyHandler = object : VolumeKeyHandler {
                override fun takes(isVolumeDown: Boolean) = currentTakes(isVolumeDown)

                override fun onPress(isVolumeDown: Boolean, isRepeat: Boolean) = currentOnPress(isVolumeDown, isRepeat)
            }
        }
        onDispose { host.volumeKeyHandler = null }
    }
}
