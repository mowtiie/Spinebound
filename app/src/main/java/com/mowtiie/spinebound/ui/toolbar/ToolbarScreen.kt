package com.mowtiie.spinebound.ui.toolbar

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.TOOLBAR_PINS
import com.mowtiie.spinebound.domain.model.ToolbarItem
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.ToolbarItemIcon
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.title
import com.mowtiie.spinebound.ui.reader.LARGE_FONT_SCALE
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlin.math.abs

private val ROW_GAP = 2.dp

@Composable
fun ToolbarScreen(uiState: ToolbarUiState, actions: ToolbarActions, modifier: Modifier = Modifier) {
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val margin = if (isAtLeastMedium) 24.dp else 16.dp

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { AppBarTitle(stringResource(R.string.toolbar_title)) },
                navigationIcon = {
                    TooltipIconButton(
                        R.drawable.ic_arrow_back,
                        stringResource(R.string.navigate_back),
                        onClick = actions.onBackClick
                    )
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(start = margin, end = margin, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ROW_GAP)
            ) {
                Preview(uiState.pinned)
                Heading(
                    stringResource(R.string.toolbar_pinned),
                    stringResource(R.string.toolbar_pinned_count, uiState.pinned.size, TOOLBAR_PINS.last)
                )
                PinnedRows(uiState, actions)
                Heading(stringResource(R.string.toolbar_more))
                if (!uiState.canPin) {
                    Text(
                        text = stringResource(R.string.toolbar_full, TOOLBAR_PINS.last),
                        modifier = Modifier.padding(bottom = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                uiState.unpinned.forEach { item ->
                    ItemRow(item) {
                        TooltipIconButton(
                            icon = R.drawable.ic_add,
                            label = stringResource(R.string.toolbar_pin, stringResource(item.title)),
                            onClick = { actions.onPin(item) },
                            enabled = uiState.canPin
                        )
                    }
                }
                OutlinedButton(
                    onClick = actions.onReset,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    enabled = !uiState.isDefault,
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding
                ) {
                    Icon(
                        painterResource(R.drawable.ic_undo),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.display_reset))
                }
            }
        }
    }
}

// How the reader's toolbar will look; only a picture of it.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Preview(pinned: List<ToolbarItem>) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            // As wide as in the reader, past this screen's margins on a 320dp window.
            modifier = Modifier.wrapContentWidth(unbounded = true),
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
        ) {
            pinned.forEach {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { ToolbarItemIcon(it) }
            }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_more_vert), contentDescription = null)
            }
        }
    }
}

@Composable
private fun Heading(title: String, count: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (count != null) {
            Text(
                text = count,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ItemRow(
    item: ToolbarItem,
    modifier: Modifier = Modifier,
    handle: (@Composable () -> Unit)? = null,
    action: @Composable () -> Unit
) {
    // With a large font the names need the room, or they break inside words.
    val hasIcon = LocalDensity.current.fontScale <= LARGE_FONT_SCALE
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (handle != null) handle() else Spacer(Modifier.width(12.dp))
            if (hasIcon) Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { ToolbarItemIcon(item) }
            Text(
                text = stringResource(item.title),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp)
            )
            action()
        }
    }
}

// Reordered by dragging a handle. A screen reader cannot drag, so each row also offers to move.
@Composable
private fun PinnedRows(uiState: ToolbarUiState, actions: ToolbarActions) {
    // Kept here so that a dropped row stays where it was put while it is being saved.
    var order by remember(uiState.pinned) { mutableStateOf(uiState.pinned) }
    var dragged by remember { mutableStateOf<ToolbarItem?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    // Rows are not all the same height once a name takes two lines.
    val heights = remember { mutableStateMapOf<ToolbarItem, Int>() }
    val gap = with(LocalDensity.current) { ROW_GAP.toPx() }

    // Where the dragged row would land: past every neighbor it has covered more than half of.
    fun target(start: Int): Int {
        var at = start
        var rest = offset
        val direction = if (rest > 0) 1 else -1
        while (at + direction in order.indices) {
            val step = (heights[order[at + direction]] ?: 0) + gap
            if (step <= gap || abs(rest) < step / 2) break
            rest -= direction * step
            at += direction
        }
        return at
    }

    val from = order.indexOf(dragged)
    val to = if (from < 0) from else target(from)
    val step = (heights[dragged] ?: 0) + gap

    fun drop(item: ToolbarItem, at: Int) {
        order = (order - item).toMutableList().apply { add(at, item) }
        actions.onMove(item, at)
    }

    Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        order.forEachIndexed { index, item ->
            key(item) {
                val isDragged = item == dragged
                // The others move aside for the one being dragged.
                val shift = when {
                    from < 0 || isDragged -> 0f
                    index in (from + 1)..to -> -step
                    index in to..<from -> step
                    else -> 0f
                }
                val settled by animateFloatAsState(
                    targetValue = shift,
                    // Once dropped the rows are already in their places.
                    animationSpec = if (dragged == null) snap() else spring(),
                    label = "toolbarRowShift"
                )
                val dragState = rememberDraggableState { offset += it }
                val moveUp = stringResource(R.string.toolbar_move_up)
                val moveDown = stringResource(R.string.toolbar_move_down)
                ItemRow(
                    item = item,
                    modifier = Modifier
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) offset else settled
                            shadowElevation = if (isDragged) 8.dp.toPx() else 0f
                        }
                        .onSizeChanged { heights[item] = it.height }
                        .semantics {
                            customActions = listOfNotNull(
                                CustomAccessibilityAction(moveUp) {
                                    drop(item, index - 1)
                                    true
                                }.takeIf { index > 0 },
                                CustomAccessibilityAction(moveDown) {
                                    drop(item, index + 1)
                                    true
                                }.takeIf { index < order.lastIndex }
                            )
                        },
                    handle = {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .draggable(
                                    state = dragState,
                                    orientation = Orientation.Vertical,
                                    startDragImmediately = true,
                                    onDragStarted = {
                                        offset = 0f
                                        dragged = item
                                    },
                                    onDragStopped = {
                                        val at = order.indexOf(item)
                                        val landed = target(at)
                                        dragged = null
                                        offset = 0f
                                        if (landed != at) drop(item, landed)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_drag_indicator),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                ) {
                    TooltipIconButton(
                        icon = R.drawable.ic_remove,
                        label = stringResource(R.string.toolbar_unpin, stringResource(item.title)),
                        onClick = { actions.onUnpin(item) },
                        enabled = uiState.canUnpin
                    )
                }
            }
        }
    }
}

@Preview
@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = 900)
@Composable
private fun ToolbarScreenPreview() {
    SpineboundTheme {
        ToolbarScreen(ToolbarUiState(isLoading = false), ToolbarActions())
    }
}
