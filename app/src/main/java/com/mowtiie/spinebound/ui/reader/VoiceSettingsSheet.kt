package com.mowtiie.spinebound.ui.reader

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.NumberFormat
import kotlin.math.roundToInt

// A sheet from the bottom, or from the side of a wide window.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceSettingsSheet(uiState: ReaderUiState, actions: ReaderActions) {
    val title = stringResource(R.string.read_aloud_voice_settings)
    if (isAtLeastExpanded()) {
        ModalSidePanel(actions.onVoiceSettingsDismiss, title = title) { VoiceSettings(uiState, actions) }
    } else {
        ModalBottomSheet(
            onDismissRequest = actions.onVoiceSettingsDismiss,
            sheetState = rememberModalBottomSheetState()
        ) { VoiceSettings(uiState, actions) }
    }
}

@Composable
private fun VoiceSettings(uiState: ReaderUiState, actions: ReaderActions, modifier: Modifier = Modifier) {
    val speech = uiState.speech ?: return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        RateSlider(R.string.read_aloud_speed, uiState.readAloudSpeed, READ_ALOUD_SPEEDS, actions.onReadAloudSpeedChange)
        RateSlider(
            R.string.read_aloud_pitch,
            uiState.readAloudPitch,
            READ_ALOUD_PITCHES,
            actions.onReadAloudPitchChange
        )
        SleepTimerChips(speech.sleepTimer, actions.onSleepTimerSelect)
        Voices(speech.voices, uiState.readAloudVoices[speech.language], actions)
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

@Composable
private fun ColumnScope.Voices(voices: List<SpeechVoice>, selected: String?, actions: ReaderActions) {
    Heading(stringResource(R.string.read_aloud_voice), Modifier.padding(top = 16.dp))
    if (voices.isEmpty()) {
        Text(stringResource(R.string.read_aloud_no_voices), style = MaterialTheme.typography.bodyMedium)
    } else {
        // A saved voice that this device lacks reads as the default, which is what is heard.
        val chosen = selected?.takeIf { id -> voices.any { it.id == id } }
        Column(Modifier.selectableGroup()) {
            VoiceRow(stringResource(R.string.read_aloud_default_voice), null, chosen == null) {
                actions.onReadAloudVoiceSelect(null)
            }
            // The engine's own names for them say nothing, so they are numbered.
            voices.forEachIndexed { index, voice ->
                val region = voice.region
                val name = if (region == null) {
                    stringResource(R.string.read_aloud_numbered_voice, index + 1)
                } else {
                    stringResource(R.string.read_aloud_regional_voice, index + 1, region)
                }
                val note = stringResource(R.string.read_aloud_needs_internet).takeIf { voice.needsNetwork }
                VoiceRow(name, note, chosen == voice.id) { actions.onReadAloudVoiceSelect(voice.id) }
            }
        }
    }
    TextButton(onClick = actions.onInstallVoiceClick, modifier = Modifier.align(Alignment.End)) {
        Text(stringResource(R.string.read_aloud_install_voices))
    }
}

@Composable
private fun VoiceRow(name: String, note: String?, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Column(Modifier.padding(vertical = 4.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            note?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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
            VoiceSettings(
                uiState = ReaderUiState(
                    speech = ReadAloudState(
                        sessionId = "preview",
                        language = "en",
                        voices = listOf(
                            SpeechVoice("one", "United States", needsNetwork = false),
                            SpeechVoice("two", "United Kingdom", needsNetwork = true)
                        )
                    )
                ),
                actions = ReaderActions()
            )
        }
    }
}
