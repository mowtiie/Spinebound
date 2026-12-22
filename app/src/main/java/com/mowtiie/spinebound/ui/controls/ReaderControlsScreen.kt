package com.mowtiie.spinebound.ui.controls

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollField
import androidx.compose.material3.ScrollFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberScrollFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.AUTO_SCROLL_SPEEDS
import com.mowtiie.spinebound.domain.model.CENTER_TAP_ZONE
import com.mowtiie.spinebound.domain.model.ReaderAction
import com.mowtiie.spinebound.domain.model.TapZonePreset
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.ChoiceDialog
import com.mowtiie.spinebound.ui.components.SettingRow
import com.mowtiie.spinebound.ui.components.SettingsGroup
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull

// What an action is being chosen for. An enum and an index, so it survives rotation.
private enum class Target { ZONE, SWIPE, VOLUME, STATUS_HOLD }

@Composable
fun ReaderControlsScreen(
    uiState: ReaderControlsUiState,
    actions: ReaderControlsActions,
    modifier: Modifier = Modifier
) {
    var target by rememberSaveable { mutableStateOf<Target?>(null) }
    var index by rememberSaveable { mutableStateOf(0) }
    val choose = { chosen: Target, at: Int ->
        target = chosen
        index = at
    }
    val isAtLeastMedium = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val margin = if (isAtLeastMedium) 24.dp else 16.dp

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { AppBarTitle(stringResource(R.string.reader_controls)) },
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
                Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(start = margin, end = margin, bottom = 24.dp)
            ) {
                SettingsGroup(
                    stringResource(R.string.toolbar_title),
                    listOf(
                        SettingRow.Entry(
                            stringResource(R.string.reader_customize_toolbar),
                            stringResource(R.string.toolbar_link_summary),
                            actions.onToolbarClick
                        )
                    ),
                    Modifier.fillMaxWidth()
                )
                TapZones(uiState.app.tapZones, actions.onPresetSelected) { choose(Target.ZONE, it) }
                ActionGroups(uiState, choose)
                SettingsGroup(
                    stringResource(R.string.display_brightness),
                    listOf(
                        SettingRow.Toggle(
                            stringResource(R.string.display_brightness_swipe),
                            uiState.isBrightnessSwipeOn,
                            actions.onBrightnessSwipeChanged
                        )
                    ),
                    Modifier.fillMaxWidth()
                )
                AutoScrollSpeed(uiState.app.autoScrollSpeed, actions.onAutoScrollSpeedSelected)
            }
        }
    }

    target?.let { open ->
        ActionDialog(open, index, uiState, actions) { target = null }
    }
}

@Composable
private fun TapZones(zones: List<ReaderAction>, onPreset: (TapZonePreset) -> Unit, onZone: (Int) -> Unit) {
    Text(
        text = stringResource(R.string.controls_tap_zones),
        modifier = Modifier
            .padding(top = 16.dp, bottom = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        zones.chunked(3).forEachIndexed { row, actions ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                actions.forEachIndexed { column, action ->
                    val zone = row * 3 + column
                    Zone(zone, action, Modifier.weight(1f).fillMaxHeight()) { onZone(zone) }
                }
            }
        }
    }
    Text(
        text = stringResource(R.string.controls_tap_zones_note),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TapZonePreset.entries.forEach { preset ->
            val isChosen = preset.zones == zones
            FilterChip(
                selected = isChosen,
                onClick = { onPreset(preset) },
                label = { Text(stringResource(preset.label())) },
                leadingIcon = if (isChosen) {
                    { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoScrollSpeed(speed: Int, onSelected: (Int) -> Unit) {
    val index = speed - AUTO_SCROLL_SPEEDS.first
    val state = rememberScrollFieldState(AUTO_SCROLL_SPEEDS.count(), index)
    val currentIndex by rememberUpdatedState(index)
    val currentOnSelected by rememberUpdatedState(onSelected)
    LaunchedEffect(index) {
        if (state.selectedOption != index) state.selectedOption = index
    }
    // Only where it comes to rest.
    LaunchedEffect(state) {
        snapshotFlow { state.selectedOption.takeUnless { state.isScrollInProgress } }
            .filterNotNull()
            .distinctUntilChanged()
            .drop(1)
            .collect { if (it != currentIndex) currentOnSelected(AUTO_SCROLL_SPEEDS.first + it) }
    }
    val title = stringResource(R.string.controls_auto_scroll_speed)
    Text(
        text = title,
        modifier = Modifier
            .padding(top = 16.dp, bottom = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
    ScrollField(
        state = state,
        contentDescription = title,
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .width(120.dp)
            .height(ScrollFieldDefaults.ScrollFieldHeight),
        fieldAccessibilityDescription = { (AUTO_SCROLL_SPEEDS.first + it).toString() },
        field = { option, selected, _ ->
            Text(
                text = (AUTO_SCROLL_SPEEDS.first + option).toString(),
                style = if (selected) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        }
    )
}

@Composable
private fun Zone(zone: Int, action: ReaderAction, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val isFixed = zone == CENTER_TAP_ZONE
    val label = stringResource(action.label())
    val shown = if (isFixed) stringResource(R.string.controls_zone_fixed, label) else label
    val description = stringResource(R.string.controls_zone_description, stringResource(zoneName(zone)), shown)
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = !isFixed,
        modifier = modifier.heightIn(min = 88.dp).semantics { contentDescription = description },
        shape = MaterialTheme.shapes.medium,
        color = when (action) {
            ReaderAction.PREVIOUS_PAGE -> colors.secondaryContainer
            ReaderAction.NEXT_PAGE -> colors.primaryContainer
            ReaderAction.CONTROLS, ReaderAction.NOTHING -> colors.surfaceContainerHighest
            else -> colors.tertiaryContainer
        }
    ) {
        Box(Modifier.padding(8.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Text(shown, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ActionGroups(uiState: ReaderControlsUiState, choose: (Target, Int) -> Unit) {
    val app = uiState.app
    SettingsGroup(
        stringResource(R.string.controls_swipes),
        listOf(
            actionRow(R.string.controls_swipe_up, app.swipeUpAction) { choose(Target.SWIPE, 0) },
            actionRow(R.string.controls_swipe_down, app.swipeDownAction) { choose(Target.SWIPE, 1) }
        ),
        Modifier.fillMaxWidth()
    )
    SettingsGroup(
        stringResource(R.string.controls_volume_keys),
        listOf(
            actionRow(R.string.controls_volume_up, app.volumeUpAction, isKey = true) { choose(Target.VOLUME, 0) },
            actionRow(R.string.controls_volume_down, app.volumeDownAction, isKey = true) { choose(Target.VOLUME, 1) }
        ),
        Modifier.fillMaxWidth()
    )
    SettingsGroup(
        stringResource(R.string.controls_status_hold),
        listOf(R.string.controls_left, R.string.controls_middle, R.string.controls_right).mapIndexed { at, name ->
            actionRow(name, app.statusHoldActions[at]) { choose(Target.STATUS_HOLD, at) }
        },
        Modifier.fillMaxWidth()
    )
}

@Composable
private fun actionRow(@StringRes title: Int, action: ReaderAction, isKey: Boolean = false, onClick: () -> Unit) =
    SettingRow.Entry(stringResource(title), stringResource(action.label(isKey)), onClick)

@Composable
private fun ActionDialog(
    target: Target,
    index: Int,
    uiState: ReaderControlsUiState,
    actions: ReaderControlsActions,
    onDismiss: () -> Unit
) {
    val app = uiState.app
    val title = when (target) {
        Target.ZONE -> zoneName(index)
        Target.SWIPE -> if (index == 0) R.string.controls_swipe_up else R.string.controls_swipe_down
        Target.VOLUME -> if (index == 0) R.string.controls_volume_up else R.string.controls_volume_down
        Target.STATUS_HOLD -> R.string.controls_status_hold
    }
    val selected = when (target) {
        Target.ZONE -> app.tapZones[index]
        Target.SWIPE -> if (index == 0) app.swipeUpAction else app.swipeDownAction
        Target.VOLUME -> if (index == 0) app.volumeUpAction else app.volumeDownAction
        Target.STATUS_HOLD -> app.statusHoldActions[index]
    }
    ChoiceDialog(
        title = stringResource(title),
        options = ReaderAction.entries,
        selected = selected,
        label = { stringResource(it.label(isKey = target == Target.VOLUME)) },
        onSelected = {
            when (target) {
                Target.ZONE -> actions.onTapZoneSelected(index, it)
                Target.SWIPE -> actions.onSwipeActionSelected(index == 0, it)
                Target.VOLUME -> actions.onVolumeActionSelected(index == 1, it)
                Target.STATUS_HOLD -> actions.onStatusHoldSelected(index, it)
            }
            onDismiss()
        },
        onDismiss = onDismiss
    )
}

// A volume key that does nothing in the reader goes on changing the volume.
@StringRes
private fun ReaderAction.label(isKey: Boolean = false): Int = when (this) {
    ReaderAction.PREVIOUS_PAGE -> R.string.action_previous_page
    ReaderAction.NEXT_PAGE -> R.string.action_next_page
    ReaderAction.CONTROLS -> R.string.action_controls
    ReaderAction.BOOKMARK -> R.string.action_bookmark
    ReaderAction.CONTENTS -> R.string.action_contents
    ReaderAction.SEARCH -> R.string.action_search
    ReaderAction.DISPLAY_SETTINGS -> R.string.reader_display_settings
    ReaderAction.DAY_NIGHT -> R.string.action_day_night
    ReaderAction.AUTO_SCROLL -> R.string.action_auto_scroll
    ReaderAction.NOTHING -> if (isKey) R.string.action_volume else R.string.action_nothing
}

@StringRes
private fun TapZonePreset.label(): Int = when (this) {
    TapZonePreset.THIRDS -> R.string.zones_thirds
    TapZonePreset.ONE_HAND -> R.string.zones_one_hand
    TapZonePreset.FORWARD -> R.string.zones_forward
    TapZonePreset.OFF -> R.string.zones_off
}

@StringRes
private fun zoneName(zone: Int): Int = listOf(
    R.string.zone_top_left,
    R.string.zone_top_middle,
    R.string.zone_top_right,
    R.string.zone_middle_left,
    R.string.zone_middle,
    R.string.zone_middle_right,
    R.string.zone_bottom_left,
    R.string.zone_bottom_middle,
    R.string.zone_bottom_right
)[zone]

@Preview
@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(widthDp = 900)
@Composable
private fun ReaderControlsPreview() {
    SpineboundTheme {
        ReaderControlsScreen(ReaderControlsUiState(isLoading = false), ReaderControlsActions())
    }
}
