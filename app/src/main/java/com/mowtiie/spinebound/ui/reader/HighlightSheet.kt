package com.mowtiie.spinebound.ui.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor

private const val QUOTE_MAX_HEIGHT_DP = 160

// What is known about a marked passage: its words, its color and its note. Changes are saved as they are made, and
// the note when the sheet is left.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HighlightSheet(highlight: Highlight, actions: ReaderActions) {
    var note by rememberSaveable(highlight.id) { mutableStateOf(highlight.note.orEmpty()) }
    val dismiss = {
        actions.onHighlightNoteChange(highlight.id, note)
        actions.onHighlightSheetDismiss()
    }
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.reader_highlight_sheet_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = highlight.text,
                modifier = Modifier
                    .heightIn(max = QUOTE_MAX_HEIGHT_DP.dp)
                    .verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic
            )
            Swatches(highlight.color) { actions.onHighlightColorSelect(highlight.id, it) }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.reader_highlight_note_label)) },
                minLines = 2,
                maxLines = 5
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val context = LocalContext.current
                TextButton(onClick = { copy(context, highlight.text) }) {
                    Text(stringResource(R.string.reader_highlight_copy))
                }
                // With the note typed so far, so that Undo brings back what was written.
                TextButton(
                    onClick = { actions.onHighlightDelete(highlight.copy(note = note.trim().ifEmpty { null })) }
                ) { Text(stringResource(R.string.reader_highlight_delete), color = MaterialTheme.colorScheme.error) }
                Box(Modifier.weight(1f))
                TextButton(onClick = dismiss) { Text(stringResource(R.string.reader_highlight_done)) }
            }
        }
    }
}

@Composable
private fun Swatches(selected: HighlightColor, onSelect: (HighlightColor) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        HighlightColor.entries.forEach { color ->
            val name = stringResource(R.string.reader_highlight_color, stringResource(color.label()))
            val isSelected = color == selected
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(color) })
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color.color())
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.align(Alignment.Center),
                            tint = MaterialTheme.colorScheme.scrim
                        )
                    }
                }
            }
        }
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}
