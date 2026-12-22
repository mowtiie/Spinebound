package com.mowtiie.spinebound.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mowtiie.spinebound.R
import kotlinx.coroutines.flow.first

// Material's widest side sheet.
private val PANEL_MAX_WIDTH = 400.dp
private const val SCRIM_ALPHA = 0.32f
private const val HALF_LUMINANCE = 0.5f

// A side sheet at the trailing edge, over what is already on screen. Without a scrim, what is beside it stays
// usable and in full view.
@Composable
fun SidePanel(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    closeLabel: String,
    modifier: Modifier = Modifier,
    hasScrim: Boolean = true,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    elevation: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    BackHandler(enabled = isOpen, onBack = onDismiss)
    Box(modifier.fillMaxSize()) {
        if (hasScrim) {
            AnimatedVisibility(visible = isOpen, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                        .dismissArea(closeLabel, onDismiss)
                )
            }
        }
        AnimatedVisibility(
            visible = isOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it }
        ) { PanelSurface(color, elevation, content = content) }
    }
}

class ModalSidePanelState(private val visibility: MutableTransitionState<Boolean>) {
    // It has arrived, so a field in it can be given the keyboard.
    val isShown: Boolean get() = visibility.isIdle && visibility.currentState

    fun close() {
        visibility.targetState = false
    }
}

// A side sheet in a window of its own, which covers the whole screen from wherever it is asked for.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModalSidePanel(
    onDismiss: () -> Unit,
    title: String? = null,
    paneName: String? = title,
    content: @Composable (ModalSidePanelState) -> Unit
) {
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    val state = remember { ModalSidePanelState(visibility) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    // Slid away before it is taken down.
    LaunchedEffect(visibility) {
        snapshotFlow { visibility.isIdle && !visibility.currentState && !visibility.targetState }.first { it }
        currentOnDismiss()
    }
    // Read out here: the new window would report its own.
    val areBarsShown = WindowInsets.areStatusBarsVisible
    val isLight = MaterialTheme.colorScheme.surfaceContainerLow.luminance() > HALF_LUMINANCE
    Dialog(
        onDismissRequest = state::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        MatchSystemBars(areBarsShown, isLight)
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().dismissArea(stringResource(R.string.close), state::close))
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it }
            ) {
                PanelSurface(
                    MaterialTheme.colorScheme.surfaceContainerLow,
                    0.dp,
                    Modifier.semantics { if (paneName != null) paneTitle = paneName }
                ) {
                    Column {
                        if (title != null) SidePanelHeader(title, state::close)
                        content(state)
                    }
                }
            }
        }
    }
}

// A dialog's window starts with the bars showing and white icons on them, whatever the screen behind it had.
@Composable
private fun MatchSystemBars(areShown: Boolean, isLight: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
        if (!areShown) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
fun SidePanelHeader(title: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
        TooltipIconButton(R.drawable.ic_close, stringResource(R.string.close), onClick = onClose)
    }
}

@Composable
private fun PanelSurface(color: Color, elevation: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxHeight().widthIn(max = PANEL_MAX_WIDTH).fillMaxWidth(),
        color = color,
        shadowElevation = elevation,
        // Square where it meets the edge of the window.
        shape = MaterialTheme.shapes.large.copy(topEnd = CornerSize(0.dp), bottomEnd = CornerSize(0.dp))
    ) {
        Box(
            Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
            )
        ) { content() }
    }
}

@Composable
private fun Modifier.dismissArea(label: String, onDismiss: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onDismiss
).semantics { contentDescription = label }
