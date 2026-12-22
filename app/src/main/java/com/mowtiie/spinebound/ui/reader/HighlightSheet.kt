@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.mowtiie.spinebound.ui.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.Highlight
import com.mowtiie.spinebound.domain.model.HighlightColor
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.ui.components.ModalSidePanel
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.isAtLeastExpanded
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

private const val QUOTE_MAX_LINES = 6

// As Readium draws it on the page.
private const val HIGHLIGHT_ALPHA = 0.3f

// How far above the baseline, as a share of the line's ascent, a strikethrough runs.
private const val STRIKE_HEIGHT = 0.3f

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
    val isAtSide = isAtLeastExpanded()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val noteFocus = remember { FocusRequester() }
    val dismiss = {
        actions.onHighlightNoteChange(highlight.id, note.text)
        actions.onHighlightSheetDismiss()
    }
    // Asked for before the sheet has arrived, the keyboard would not come up.
    val focusNoteOnce: @Composable (() -> Boolean) -> Unit = { isShown ->
        LaunchedEffect(focusesNote) {
            if (!focusesNote) return@LaunchedEffect
            snapshotFlow(isShown).first { it }
            noteFocus.requestFocus()
            actions.onHighlightNoteFocus()
        }
    }
    val content: @Composable (() -> Unit) -> Unit = { close ->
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
    if (isAtSide) {
        ModalSidePanel(dismiss, paneName = stringResource(R.string.reader_highlight_sheet_title)) { panel ->
            focusNoteOnce { panel.isShown }
            content(panel::close)
        }
    } else {
        ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheetState) {
            focusNoteOnce { sheetState.currentValue == SheetValue.Expanded }
            // Slides the sheet away before it is removed.
            content { scope.launch { sheetState.hide() }.invokeOnCompletion { dismiss() } }
        }
    }
}

// The passage as it looks on the page, the pen, and the note; the actions stay below, above the keyboard.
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
    // Named for screen readers, as the sheet shows no title.
    val title = stringResource(R.string.reader_highlight_sheet_title)
    Column(
        Modifier
            .imePadding()
            .navigationBarsPadding()
            .semantics { paneTitle = title }
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PassageCard(highlight)
            PenCard(highlight.style, highlight.color, onStyleSelect, onColorSelect)
            NoteField(note, onNoteChange, noteFocus)
        }
        HorizontalDivider()
        ActionBar(onCopy, onShare, onDelete, onDone)
    }
}

// The words drawn with their pen, and where and when they were marked.
@Composable
private fun PassageCard(highlight: Highlight) {
    val style = MaterialTheme.typography.bodyLarge
    // In lines, so that it grows with the reader's font size.
    val maxHeight = with(LocalDensity.current) { style.lineHeight.toDp() * QUOTE_MAX_LINES }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.large) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PennedText(
                highlight = highlight,
                style = style,
                modifier = Modifier
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
            )
            val made = DateFormat.getDateInstance().format(Date(highlight.createdAt))
            Text(
                text = listOfNotNull(highlight.locator.title?.takeIf { it.isNotBlank() }, made).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// The words highlighted, drawn with their pen.
@Composable
internal fun PennedText(highlight: Highlight, style: TextStyle, modifier: Modifier = Modifier) {
    val ink = highlight.color.color()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = if (highlight.style == HighlightStyle.HIGHLIGHT) {
            AnnotatedString(highlight.text, SpanStyle(background = ink.copy(alpha = HIGHLIGHT_ALPHA)))
        } else {
            AnnotatedString(highlight.text)
        },
        modifier = modifier.penLines(highlight.style, ink) { layout },
        style = style,
        onTextLayout = { layout = it }
    )
}

// The lines a pen draws, in its color rather than the text's, under or through each line of words.
private fun Modifier.penLines(style: HighlightStyle, ink: Color, layout: () -> TextLayoutResult?): Modifier =
    drawWithContent {
        drawContent()
        val text = layout() ?: return@drawWithContent
        repeat(text.lineCount) { line ->
            val left = text.getLineLeft(line)
            val right = text.getLineRight(line)
            val baseline = text.getLineBaseline(line)
            val under = baseline + 3.dp.toPx()
            when (style) {
                HighlightStyle.HIGHLIGHT -> Unit

                HighlightStyle.UNDERLINE ->
                    drawLine(ink, Offset(left, under), Offset(right, under), 2.dp.toPx())

                HighlightStyle.STRIKETHROUGH -> {
                    val middle = baseline - (baseline - text.getLineTop(line)) * STRIKE_HEIGHT
                    drawLine(ink, Offset(left, middle), Offset(right, middle), 2.dp.toPx())
                }

                HighlightStyle.SQUIGGLY -> drawWave(ink, left, right, under)
            }
        }
    }

@Composable
private fun PenCard(
    style: HighlightStyle,
    color: HighlightColor,
    onStyleSelect: (HighlightStyle) -> Unit,
    onColorSelect: (HighlightColor) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PenGroup(R.string.reader_highlight_style_title) { StyleButtons(style, onStyleSelect) }
            PenGroup(R.string.reader_highlight_color_title) { Swatches(color, onColorSelect) }
        }
    }
}

// A heading at the start of its controls, which are no wider than this.
@Composable
private fun PenGroup(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title)
        content()
    }
}

// Connected button group, as for the library's layouts; each names itself in a tooltip.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StyleButtons(selected: HighlightStyle, onSelect: (HighlightStyle) -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        HighlightStyle.entries.forEachIndexed { index, style ->
            val label = stringResource(style.label())
            // The tooltip passes no width on, so each button gets its share from a box around it.
            Box(Modifier.weight(1f)) {
                Tooltip(label) {
                    ToggleButton(
                        checked = style == selected,
                        onCheckedChange = { onSelect(style) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { role = Role.RadioButton },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            HighlightStyle.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        // The default unchecked container is nearly the card's own color.
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(painterResource(style.icon()), contentDescription = label)
                    }
                }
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
            val name = stringResource(color.label())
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
        label = { Text(stringResource(R.string.reader_highlight_note_label)) },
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

// Removing apart from the rest, at the start; leaving at the end.
@Composable
private fun ActionBar(onCopy: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit, onDone: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TooltipIconButton(
            R.drawable.ic_delete,
            stringResource(R.string.reader_highlight_delete),
            onDelete,
            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
        )
        Spacer(Modifier.weight(1f))
        TooltipIconButton(R.drawable.ic_content_copy, stringResource(R.string.reader_highlight_copy), onCopy)
        TooltipIconButton(R.drawable.ic_share, stringResource(R.string.reader_highlight_share), onShare)
        Spacer(Modifier.width(8.dp))
        Button(onClick = onDone, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.reader_highlight_done))
        }
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}

@Composable
private fun SheetPreview(note: String?, style: HighlightStyle = HighlightStyle.HIGHLIGHT) {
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
                    createdAt = 0,
                    style = style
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

@Preview(name = "Underline")
@Composable
private fun HighlightSheetUnderlinePreview() = SheetPreview(null, HighlightStyle.UNDERLINE)

@Preview(name = "Strikethrough")
@Composable
private fun HighlightSheetStrikePreview() = SheetPreview(null, HighlightStyle.STRIKETHROUGH)

@Preview(name = "Squiggly, long note")
@Composable
private fun HighlightSheetSquigglyPreview() =
    SheetPreview("A note long enough to run over more than one line, to see the field grow.", HighlightStyle.SQUIGGLY)
