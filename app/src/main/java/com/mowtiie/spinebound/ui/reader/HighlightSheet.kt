package com.mowtiie.spinebound.ui.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

private const val QUOTE_MAX_LINES = 6

// What is known about a marked passage: its words, its color and its note. Changes are saved as they are made, and
// the note when the sheet is left.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HighlightSheet(highlight: Highlight, uiState: ReaderUiState, actions: ReaderActions) {
    val focusesNote = uiState.focusesHighlightNote
    var note by rememberSaveable(highlight.id, stateSaver = TextFieldValue.Saver) {
        // The cursor after what is already written, not before it.
        val written = highlight.note.orEmpty()
        mutableStateOf(TextFieldValue(written, TextRange(written.length)))
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val noteFocus = remember { FocusRequester() }
    val dismiss = {
        actions.onHighlightNoteChange(highlight.id, note.text)
        actions.onHighlightSheetDismiss()
    }
    // Slides the sheet away before it is removed.
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { dismiss() }
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheetState) {
        // Asked for before the sheet has arrived, the keyboard would not come up.
        LaunchedEffect(focusesNote) {
            if (!focusesNote) return@LaunchedEffect
            snapshotFlow { sheetState.currentValue }.first { it == SheetValue.Expanded }
            noteFocus.requestFocus()
            actions.onHighlightNoteFocus()
        }
        val context = LocalContext.current
        HighlightSheetContent(
            highlight = highlight,
            note = note,
            onNoteChange = { note = it },
            noteFocus = noteFocus,
            onColorSelect = { actions.onHighlightColorSelect(highlight.id, it) },
            onStyleSelect = { actions.onHighlightStyleSelect(highlight.id, it) },
            onCopy = { copy(context, highlight.text) },
            onShare = {
                share(context, shareText(highlight.text, uiState.bookTitle, uiState.bookAuthor, note.text))
            },
            // With the note typed so far, so that Undo brings back what was written.
            onDelete = { actions.onHighlightDelete(highlight.copy(note = note.text.trim().ifEmpty { null })) },
            onDone = close
        )
    }
}

@Composable
private fun HighlightSheetContent(
    highlight: Highlight,
    note: TextFieldValue,
    onNoteChange: (TextFieldValue) -> Unit,
    noteFocus: FocusRequester,
    onColorSelect: (HighlightColor) -> Unit,
    onStyleSelect: (HighlightStyle) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        Header(highlight, onDelete)
        HorizontalDivider()
        Column(
            modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Quote(highlight)
                PassageActions(onCopy, onShare)
            }
            Section(R.string.reader_highlight_style_heading) { StyleButtons(highlight.style, onStyleSelect) }
            Section(R.string.reader_highlight_color_heading) { Swatches(highlight.color, onColorSelect) }
            Section(R.string.reader_highlight_note_label) { NoteField(note, onNoteChange, noteFocus) }
            Button(onClick = onDone, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.reader_highlight_done))
            }
        }
    }
}

@Composable
private fun Header(highlight: Highlight, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.reader_highlight_sheet_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge
            )
            val made = DateFormat.getDateInstance().format(Date(highlight.createdAt))
            Text(
                text = listOfNotNull(highlight.locator.title?.takeIf { it.isNotBlank() }, made).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TooltipIconButton(
            R.drawable.ic_delete,
            stringResource(R.string.reader_highlight_delete),
            onDelete,
            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
        )
    }
}

// What can be done with the words themselves, kept next to them.
@Composable
private fun PassageActions(onCopy: () -> Unit, onShare: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PassageAction(R.drawable.ic_content_copy, R.string.reader_highlight_copy, onCopy)
        PassageAction(R.drawable.ic_share, R.string.reader_highlight_share, onShare)
    }
}

@Composable
private fun PassageAction(icon: Int, label: Int, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(label))
    }
}

// Connected button group, as for the library's layouts.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StyleButtons(selected: HighlightStyle, onSelect: (HighlightStyle) -> Unit) {
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        HighlightStyle.entries.forEachIndexed { index, style ->
            ToggleButton(
                checked = style == selected,
                onCheckedChange = { onSelect(style) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    HighlightStyle.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                // The default unchecked container is nearly the sheet's own color.
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.semantics { role = Role.RadioButton }
            ) {
                Icon(
                    painter = painterResource(style.icon()),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize)
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(style.label()))
            }
        }
    }
}

private fun HighlightStyle.icon(): Int = when (this) {
    HighlightStyle.HIGHLIGHT -> R.drawable.ic_ink_highlighter
    HighlightStyle.UNDERLINE -> R.drawable.ic_format_underlined
    HighlightStyle.STRIKETHROUGH -> R.drawable.ic_format_strikethrough
    HighlightStyle.SQUIGGLY -> R.drawable.ic_format_underlined_squiggle
}

private fun HighlightStyle.label(): Int = when (this) {
    HighlightStyle.HIGHLIGHT -> R.string.reader_highlight
    HighlightStyle.UNDERLINE -> R.string.reader_highlight_underline
    HighlightStyle.STRIKETHROUGH -> R.string.reader_highlight_strikethrough
    HighlightStyle.SQUIGGLY -> R.string.reader_highlight_squiggly
}

// The passage, with a bar in its color down the side, or a line under the words for an underline.
@Composable
private fun Quote(highlight: Highlight) {
    val style = MaterialTheme.typography.bodyLarge
    // In lines, so that it grows with the reader's font size.
    val maxHeight = with(LocalDensity.current) { style.lineHeight.toDp() * QUOTE_MAX_LINES }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.medium) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (highlight.style == HighlightStyle.HIGHLIGHT) {
                Box(
                    Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(highlight.color.color())
                )
            }
            Text(
                text = highlight.text,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState()),
                style = if (highlight.style == HighlightStyle.UNDERLINE) {
                    style.copy(textDecoration = TextDecoration.Underline)
                } else {
                    style
                }
            )
        }
    }
}

@Composable
private fun Section(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun Swatches(selected: HighlightColor, onSelect: (HighlightColor) -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        HighlightColor.entries.forEach { color ->
            val name = stringResource(R.string.reader_highlight_color, stringResource(color.label()))
            val isSelected = color == selected
            // A ring as well as the check, so the choice does not rest on the colors.
            val ring = if (isSelected) {
                Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(color) })
                    .then(ring)
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color.color()),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.scrim
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteField(note: TextFieldValue, onNoteChange: (TextFieldValue) -> Unit, focus: FocusRequester) {
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus),
        placeholder = { Text(stringResource(R.string.reader_highlight_note_hint)) },
        trailingIcon = if (note.text.isEmpty()) {
            null
        } else {
            {
                TooltipIconButton(
                    R.drawable.ic_close,
                    stringResource(R.string.reader_highlight_note_clear),
                    onClick = { onNoteChange(TextFieldValue()) }
                )
            }
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        // One line until there is more to show.
        minLines = 1,
        maxLines = 6
    )
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}

@Composable
private fun SheetPreview(note: String?) {
    SpineboundTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            HighlightSheetContent(
                highlight = Highlight(
                    id = 1,
                    bookId = 1,
                    locator = checkNotNull(
                        Locator.fromJSON(
                            JSONObject(
                                """{"href":"chapter1.xhtml","type":"application/xhtml+xml","title":"Chapter 1"}"""
                            )
                        )
                    ),
                    text = "Miss Brooke had that kind of beauty which seems to be thrown into relief by poor dress.",
                    color = HighlightColor.GREEN,
                    note = note,
                    progression = 0.1f,
                    createdAt = 0
                ),
                note = TextFieldValue(note.orEmpty()),
                onNoteChange = {},
                noteFocus = remember { FocusRequester() },
                onColorSelect = {},
                onStyleSelect = {},
                onCopy = {},
                onShare = {},
                onDelete = {},
                onDone = {}
            )
        }
    }
}

@Preview(name = "With a note")
@Preview(name = "With a note, dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HighlightSheetNotePreview() = SheetPreview("Come back to this")

@Preview(name = "No note")
@Composable
private fun HighlightSheetEmptyPreview() = SheetPreview(null)
