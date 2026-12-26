package com.mowtiie.spinebound.ui.reader

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.data.readaloud.ReadAloudState
import com.mowtiie.spinebound.domain.model.READ_ALOUD_PITCHES
import com.mowtiie.spinebound.domain.model.READ_ALOUD_SPEEDS
import com.mowtiie.spinebound.domain.model.READ_ALOUD_STEP
import com.mowtiie.spinebound.domain.model.SleepTimer
import com.mowtiie.spinebound.domain.model.SpeechVoice
import com.mowtiie.spinebound.ui.components.ModalSidePanel
import com.mowtiie.spinebound.ui.components.SidePanelHeader
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.NumberFormat
import kotlin.math.roundToInt

// A sheet from the bottom, or from the side of a wide window.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceSettingsSheet(uiState: ReaderUiState, actions: ReaderActions) {
    val title = stringResource(R.string.read_aloud_voice_settings)
    // Held here, so that they survive the change between the bottom and the side sheet.
    val isOnVoices = rememberSaveable { mutableStateOf(false) }
    // Kept from the opening of the page, so that choosing a voice does not move to another region. Empty is the
    // group without a name.
    val region = rememberSaveable { mutableStateOf<String?>(null) }
    if (isAtLeastExpanded()) {
        ModalSidePanel(actions.onVoiceSettingsDismiss, paneName = title) { panel ->
            VoiceSheetContent(uiState, actions, isOnVoices, region, header = { SidePanelHeader(title, panel::close) })
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = actions.onVoiceSettingsDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) { VoiceSheetContent(uiState, actions, isOnVoices, region) }
    }
}

// The settings, or in their place the page of voices. header is the settings' own title, where there is one.
@Composable
private fun VoiceSheetContent(
    uiState: ReaderUiState,
    actions: ReaderActions,
    isOnVoicesState: MutableState<Boolean>,
    regionState: MutableState<String?>,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {}
) {
    val speech = uiState.speech ?: return
    val groups = remember(speech.voices) { voiceGroups(speech.voices) }
    // A saved voice that this device lacks reads as the default, which is what is heard.
    val chosen = uiState.readAloudVoices[speech.language]?.takeIf { id -> speech.voices.any { it.id == id } }
    val deviceRegion = LocalConfiguration.current.locales[0].displayCountry
    var isOnVoices by isOnVoicesState
    var region by regionState

    if (isOnVoices && groups.isNotEmpty()) {
        BackHandler { isOnVoices = false }
        VoicePage(
            groups = groups,
            shown = groups.firstOrNull { it.region.orEmpty() == region }
                ?: checkNotNull(startingGroup(groups, chosen, deviceRegion)),
            chosen = chosen,
            isPlaying = speech.isPlaying,
            actions = actions,
            onRegionSelect = { region = it.orEmpty() },
            onBack = { isOnVoices = false },
            modifier = modifier
        )
    } else {
        Column(modifier.fillMaxWidth()) {
            header()
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            ) {
                RateSlider(
                    R.string.read_aloud_speed,
                    uiState.readAloudSpeed,
                    READ_ALOUD_SPEEDS,
                    actions.onReadAloudSpeedChange
                )
                RateSlider(
                    R.string.read_aloud_pitch,
                    uiState.readAloudPitch,
                    READ_ALOUD_PITCHES,
                    actions.onReadAloudPitchChange
                )
                SleepTimerChips(speech.sleepTimer, actions.onSleepTimerSelect)
                if (groups.isEmpty()) {
                    NoVoices(actions.onInstallVoiceClick)
                } else {
                    ChosenVoiceRow(groups, chosen) {
                        region = startingGroup(groups, chosen, deviceRegion)?.region.orEmpty()
                        isOnVoices = true
                    }
                }
            }
        }
    }
}

// Saved when let go, so that the voice does not restart for every step passed.
@Composable
private fun RateSlider(name: Int, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    var dragged by remember(value) { mutableFloatStateOf(value) }
    val label = stringResource(name)
    val times = stringResource(R.string.read_aloud_rate, NumberFormat.getNumberInstance().format(dragged.toDouble()))
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Heading(label)
        Text(times, style = MaterialTheme.typography.labelLarge)
    }
    Slider(
        value = dragged,
        onValueChange = { dragged = (it / READ_ALOUD_STEP).roundToInt() * READ_ALOUD_STEP },
        onValueChangeFinished = { onChange(dragged) },
        valueRange = range,
        steps = ((range.endInclusive - range.start) / READ_ALOUD_STEP).roundToInt() - 1,
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = times
        }
    )
}

@Composable
private fun SleepTimerChips(selected: SleepTimer, onSelect: (SleepTimer) -> Unit) {
    Heading(stringResource(R.string.read_aloud_sleep_timer), Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SleepTimer.entries.forEach { timer ->
            val minutes = timer.minutes
            FilterChip(
                selected = timer == selected,
                onClick = { onSelect(timer) },
                label = {
                    Text(
                        when {
                            minutes != null -> stringResource(R.string.read_aloud_minutes, minutes)
                            timer == SleepTimer.OFF -> stringResource(R.string.read_aloud_timer_off)
                            else -> stringResource(R.string.read_aloud_end_of_chapter)
                        }
                    )
                }
            )
        }
    }
}

// The voice in use, leading to the page where it is chosen.
@Composable
private fun ChosenVoiceRow(groups: List<VoiceGroup>, chosen: String?, onClick: () -> Unit) {
    val group = groups.firstOrNull { it.voices.any { voice -> voice.id == chosen } }
    val summary = if (group == null) {
        stringResource(R.string.read_aloud_default_voice)
    } else {
        val number = group.voices.indexOfFirst { it.id == chosen } + 1
        group.region?.let { stringResource(R.string.read_aloud_regional_voice, number, it) }
            ?: stringResource(R.string.read_aloud_numbered_voice, number)
    }
    Row(
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(stringResource(R.string.read_aloud_voice), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun ColumnScope.NoVoices(onInstallClick: () -> Unit) {
    Heading(stringResource(R.string.read_aloud_voice), Modifier.padding(top = 16.dp))
    Text(stringResource(R.string.read_aloud_no_voices), style = MaterialTheme.typography.bodyMedium)
    InstallVoicesButton(onInstallClick)
}

// The header stays put and the voices scroll under it. It can be listened to from here.
@Composable
private fun VoicePage(
    groups: List<VoiceGroup>,
    shown: VoiceGroup,
    chosen: String?,
    isPlaying: Boolean,
    actions: ReaderActions,
    onRegionSelect: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TooltipIconButton(R.drawable.ic_arrow_back, stringResource(R.string.read_aloud_voice_back), onBack)
            Text(
                text = stringResource(R.string.read_aloud_voice),
                modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge
            )
            TooltipIconButton(
                icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow,
                label = stringResource(if (isPlaying) R.string.read_aloud_pause else R.string.read_aloud_play),
                onClick = actions.onReadAloudPlayPause
            )
        }
        if (groups.size > 1) {
            // Starting at the shown region, which may be far along.
            LazyRow(
                state = rememberLazyListState(initialFirstVisibleItemIndex = groups.indexOf(shown)),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(groups) { group ->
                    FilterChip(
                        selected = group == shown,
                        onClick = { onRegionSelect(group.region) },
                        label = { Text(group.region ?: stringResource(R.string.read_aloud_other_region)) }
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false).selectableGroup(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
        ) {
            item {
                VoiceRow(stringResource(R.string.read_aloud_default_voice), null, chosen == null) {
                    actions.onReadAloudVoiceSelect(null)
                }
            }
            // The engine's own names for them say nothing, so they are numbered.
            itemsIndexed(shown.voices, key = { _, voice -> voice.id }) { index, voice ->
                VoiceRow(
                    name = stringResource(R.string.read_aloud_numbered_voice, index + 1),
                    note = stringResource(R.string.read_aloud_needs_internet).takeIf { voice.needsNetwork },
                    isSelected = chosen == voice.id
                ) { actions.onReadAloudVoiceSelect(voice.id) }
            }
            item {
                Column(Modifier.fillMaxWidth()) { InstallVoicesButton(actions.onInstallVoiceClick) }
            }
        }
    }
}

@Composable
private fun ColumnScope.InstallVoicesButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.align(Alignment.End)) {
        Text(stringResource(R.string.read_aloud_install_voices))
    }
}

@Composable
private fun VoiceRow(name: String, note: String?, isSelected: Boolean, onClick: () -> Unit) {
    val highlight = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(highlight)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            note?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (isSelected) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
    }
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 1000)
@Composable
private fun VoiceSettingsPreview() {
    SpineboundTheme {
        Surface {
            VoiceSheetContent(
                previewState(),
                ReaderActions(),
                remember { mutableStateOf(false) },
                remember { mutableStateOf(null) }
            )
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 1000)
@Composable
private fun VoicePagePreview() {
    SpineboundTheme {
        Surface {
            VoiceSheetContent(
                previewState(),
                ReaderActions(),
                remember { mutableStateOf(true) },
                remember { mutableStateOf(null) }
            )
        }
    }
}

private fun previewState() = ReaderUiState(
    speech = ReadAloudState(
        sessionId = "preview",
        language = "en",
        voices = listOf(
            SpeechVoice("one", "United States", needsNetwork = false),
            SpeechVoice("two", "United States", needsNetwork = true),
            SpeechVoice("three", "United Kingdom", needsNetwork = false)
        )
    ),
    readAloudVoices = mapOf("en" to "one")
)
