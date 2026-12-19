package com.mowtiie.spinebound.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.formatPublishedDate
import java.util.Locale

private const val DESCRIPTION_MIN_LINES = 3
private const val DESCRIPTION_MAX_LINES = 8
private const val MILLIS_PER_DAY = 86_400_000L

// Room for the restore button, which the date field's touch area leaves free.
private val RESTORE_BUTTON_WIDTH = 48.dp

// A hint is the supporting text, and gives way to an error while there is one.
@Composable
internal fun EditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isEdited: Boolean,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    isSingleLine: Boolean = true,
    minLines: Int = DESCRIPTION_MIN_LINES,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    imeAction: ImeAction = ImeAction.Next
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        trailingIcon = restoreButton(isEdited, onRestore),
        supportingText = (error ?: hint)?.let { { Text(it) } },
        isError = error != null,
        singleLine = isSingleLine,
        minLines = if (isSingleLine) 1 else minLines,
        maxLines = if (isSingleLine) 1 else DESCRIPTION_MAX_LINES,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction
        )
    )
}

@Composable
private fun restoreButton(isEdited: Boolean, onRestore: () -> Unit): (@Composable () -> Unit)? {
    if (!isEdited) return null
    return {
        TooltipIconButton(
            icon = R.drawable.ic_undo,
            label = stringResource(R.string.edit_restore_field),
            onClick = onRestore
        )
    }
}

private data class LanguageOption(val tag: String, val name: String)

private fun languageName(tag: String): String = Locale.forLanguageTag(tag).displayName.ifEmpty { tag }

// The languages of the device's list that have a name, in the device's own language.
private fun availableLanguages(): List<LanguageOption> = Locale.getISOLanguages()
    .map { LanguageOption(it, Locale.forLanguageTag(it).displayLanguage) }
    .filter { it.name.isNotBlank() && !it.name.equals(it.tag, ignoreCase = true) }
    .distinctBy { it.name }
    .sortedBy { it.name }

// Typed into to narrow the list, which is why it is not the button the date is.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageField(
    tag: String?,
    onChange: (String?) -> Unit,
    isEdited: Boolean,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    // What is being typed; null while the field shows the language chosen.
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val languages = remember { availableLanguages() }
    val shownName = tag?.let(::languageName).orEmpty()
    val typed = query.orEmpty().trim()
    val matches = remember(typed, languages) {
        if (typed.isEmpty()) {
            languages
        } else {
            languages.filter { it.name.contains(typed, ignoreCase = true) || it.tag.equals(typed, ignoreCase = true) }
        }
    }
    fun close() {
        isExpanded = false
        query = null
    }
    ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = { isExpanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = query ?: shownName,
            onValueChange = { typed ->
                // The first key typed replaces the language shown, as in a search; erasing starts from its name.
                query = if (query == null && shownName.isNotEmpty() && typed.startsWith(shownName)) {
                    typed.removePrefix(shownName)
                } else {
                    typed
                }
                isExpanded = true
            },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            label = { Text(stringResource(R.string.edit_field_language)) },
            trailingIcon = restoreButton(isEdited, onRestore),
            supportingText = { Text(stringResource(R.string.edit_hint_language)) },
            singleLine = true
        )
        ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = ::close) {
            if (typed.isEmpty()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.edit_language_none)) },
                    onClick = {
                        onChange(null)
                        close()
                    }
                )
            }
            matches.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.name) },
                    onClick = {
                        onChange(language.tag)
                        close()
                    }
                )
            }
        }
    }
}

// Read-only, and opens the date picker. The picker works in days at midnight UTC, which is how a date is kept.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PublishedField(
    millis: Long?,
    onChange: (Long?) -> Unit,
    isEdited: Boolean,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val pickLabel = stringResource(R.string.edit_published_pick)
    Box(modifier) {
        OutlinedTextField(
            value = millis?.let(::formatPublishedDate).orEmpty(),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            label = { Text(stringResource(R.string.edit_field_published)) },
            trailingIcon = restoreButton(isEdited, onRestore),
            singleLine = true
        )
        // Over the field, so that a touch anywhere but on the restore button opens the picker, which a screen
        // reader announces as a button.
        Box(
            Modifier
                .matchParentSize()
                .padding(end = if (isEdited) RESTORE_BUTTON_WIDTH else 0.dp)
                .clickable(onClickLabel = pickLabel, role = Role.Button) { isPicking = true }
        )
    }
    if (isPicking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = millis)
        DatePickerDialog(
            onDismissRequest = { isPicking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        isPicking = false
                        val picked = state.selectedDateMillis
                        // The same day as before is not a change, whatever time of day the book gave.
                        val isSameDay = picked != null && millis != null &&
                            Math.floorDiv(picked, MILLIS_PER_DAY) == Math.floorDiv(millis, MILLIS_PER_DAY)
                        if (!isSameDay) onChange(picked)
                    }
                ) { Text(stringResource(R.string.edit_published_ok)) }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            isPicking = false
                            onChange(null)
                        }
                    ) { Text(stringResource(R.string.edit_published_clear)) }
                    TextButton(onClick = { isPicking = false }) { Text(stringResource(R.string.cancel)) }
                }
            }
        ) { DatePicker(state = state) }
    }
}
