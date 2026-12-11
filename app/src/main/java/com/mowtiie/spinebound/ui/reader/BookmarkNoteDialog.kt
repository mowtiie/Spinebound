package com.mowtiie.spinebound.ui.reader

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R

// Bookmarking a page asks for a note first. The note may be left empty; only Cancel leaves the page unmarked.
@Composable
internal fun BookmarkNoteDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val note = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_bookmark_note_title)) },
        text = {
            OutlinedTextField(
                state = note,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                label = { Text(stringResource(R.string.reader_bookmark_note_label)) }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(note.text.toString())
            }) { Text(stringResource(R.string.reader_bookmark_note_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
