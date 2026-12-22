package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.BuiltInLook
import com.mowtiie.spinebound.domain.model.LookStyle
import com.mowtiie.spinebound.domain.model.MIN_BRIGHTNESS
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.domain.model.isShowing
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.TooltipIconButton

private const val MAX_NAME_LENGTH = 24

@Composable
internal fun ThemeTab(settings: ReaderSettings, textColor: Int, pageColor: Int, actions: DisplayActions) {
    var isEditingColors by rememberSaveable { mutableStateOf(false) }
    // The name of the saved look a dialog is about: its menu, renaming it, or (empty) saving a new one.
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    val expandSheet = LocalExpandSheet.current
    TabColumn(actions) {
        SectionTitle(R.string.display_page_color)
        ThemeSwatches(settings, actions.onThemeSelected)
        SectionTitle(R.string.display_looks)
        LookCards(
            settings = settings,
            onApply = actions.onLookApplied,
            onMenu = { menuFor = it },
            onSave = { naming = "" }
        )
        if (settings.theme == ReaderTheme.CUSTOM) {
            TextButton(
                onClick = {
                    isEditingColors = !isEditingColors
                    if (isEditingColors) expandSheet()
                }
            ) {
                Text(
                    stringResource(if (isEditingColors) R.string.display_colors_done else R.string.display_colors_edit)
                )
            }
            if (isEditingColors) ColorEditor(settings.textColor, settings.pageColor, actions.onColorsChanged)
        }
        SectionDivider()
        Brightness(settings, actions)
        SectionDivider()
        Warmth(settings.warmth, actions.onWarmthChanged)
    }
    menuFor?.let { name ->
        LookMenu(
            name = name,
            onUpdate = {
                actions.onLookSaved(name, textColor, pageColor)
                menuFor = null
            },
            onRename = {
                naming = name
                menuFor = null
            },
            onDelete = {
                actions.onLookDeleted(name)
                menuFor = null
            },
            onDismiss = { menuFor = null }
        )
    }
    naming?.let { oldName ->
        val builtInNames = BuiltInLook.entries.map { stringResource(it.label()) }
        NameDialog(
            oldName = oldName,
            taken = settings.savedLooks.map { it.name } - oldName + builtInNames,
            onConfirm = {
                if (oldName.isEmpty()) {
                    actions.onLookSaved(it, textColor, pageColor)
                } else {
                    actions.onLookRenamed(oldName, it)
                }
                naming = null
            },
            onDismiss = { naming = null }
        )
    }
}

@Composable
private fun Brightness(settings: ReaderSettings, actions: DisplayActions) {
    val context = LocalContext.current
    val brightness = settings.brightness
    SectionTitle(R.string.display_brightness)
    SwitchRow(R.string.display_brightness_system, brightness == null) { useSystem ->
        actions.onBrightnessChanged(if (useSystem) null else systemBrightness(context))
    }
    if (brightness != null) {
        LevelSlider(R.string.display_brightness, brightness, MIN_BRIGHTNESS..1f, actions.onBrightnessChanged)
    }
    SwitchRow(R.string.display_brightness_swipe, settings.brightnessSwipe, actions.onBrightnessSwipeChanged)
}

@Composable
private fun Warmth(warmth: Float, onChanged: (Float) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(R.string.display_warmth, Modifier.weight(1f))
        if (warmth > 0f) {
            TooltipIconButton(
                icon = R.drawable.ic_undo,
                label = stringResource(R.string.display_reset_group, stringResource(R.string.display_warmth)),
                onClick = { onChanged(0f) }
            )
        }
    }
    LevelSlider(R.string.display_warmth, warmth, 0f..1f, onChanged)
}

// Follows the finger, so the light changes as it moves.
@Composable
private fun LevelSlider(
    @StringRes label: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChanged: (Float) -> Unit
) {
    val name = stringResource(label)
    val state = rememberSliderState(value = value, trackRange = range)
    LaunchedEffect(value) { state.value = value }
    Slider(
        state = state,
        onValueChange = {
            state.value = it
            onChanged(it)
        },
        modifier = Modifier.semantics { contentDescription = name }
    )
}

@Composable
private fun ThemeSwatches(settings: ReaderSettings, onSelected: (ReaderTheme) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ReaderTheme.entries.forEach { theme ->
            val isSelected = theme == settings.theme
            Column(
                modifier = Modifier
                    .defaultMinSize(minWidth = 56.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelected(theme) }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Swatch(theme.fill(settings), theme.ink(settings), isSelected)
                Text(stringResource(theme.label()), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Swatch(fill: Brush, ink: Color, isSelected: Boolean) {
    val ring = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(fill)
            .border(if (isSelected) 3.dp else 1.dp, ring, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = ink)
    }
}

// The color of the page itself. Auto has none of its own.
internal fun ReaderTheme.paper(settings: ReaderSettings): Color = when (this) {
    ReaderTheme.AUTO, ReaderTheme.DAY -> Color(PageTheme.DAY.pageColor)
    ReaderTheme.SEPIA -> Color(PageTheme.SEPIA.pageColor)
    ReaderTheme.NIGHT -> Color(PageTheme.NIGHT.pageColor)
    ReaderTheme.CUSTOM -> Color(settings.pageColor)
}

// Auto is shown as half a day page and half a night one.
private fun ReaderTheme.fill(settings: ReaderSettings): Brush = when (this) {
    ReaderTheme.AUTO -> Brush.linearGradient(
        0.5f to Color(PageTheme.DAY.pageColor),
        0.5f to Color(PageTheme.NIGHT.pageColor)
    )

    ReaderTheme.DAY -> SolidColor(Color(PageTheme.DAY.pageColor))

    ReaderTheme.SEPIA -> SolidColor(Color(PageTheme.SEPIA.pageColor))

    ReaderTheme.NIGHT -> SolidColor(Color(PageTheme.NIGHT.pageColor))

    ReaderTheme.CUSTOM -> SolidColor(Color(settings.pageColor))
}

internal fun ReaderTheme.ink(settings: ReaderSettings): Color = when (this) {
    // Over both halves at once.
    ReaderTheme.AUTO -> Color.Gray

    ReaderTheme.DAY -> Color(PageTheme.DAY.textColor)

    ReaderTheme.SEPIA -> Color(PageTheme.SEPIA.textColor)

    ReaderTheme.NIGHT -> Color(PageTheme.NIGHT.textColor)

    ReaderTheme.CUSTOM -> Color(settings.textColor)
}

@Composable
private fun LookCards(
    settings: ReaderSettings,
    onApply: (LookStyle) -> Unit,
    onMenu: (String) -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BuiltInLook.entries.forEach { look ->
            LookCard(stringResource(look.label()), look.style, settings.isShowing(look.style), onApply)
        }
        settings.savedLooks.forEach { look ->
            LookCard(look.name, look.style, settings.isShowing(look.style), onApply, onMenu = { onMenu(look.name) })
        }
        SaveCard(onSave)
    }
}

@Composable
private fun LookCard(
    name: String,
    style: LookStyle,
    isShown: Boolean,
    onApply: (LookStyle) -> Unit,
    onMenu: (() -> Unit)? = null
) {
    val ring = if (isShown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .widthIn(min = 96.dp, max = 144.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color(style.pageColor))
            .border(if (isShown) 3.dp else 1.dp, ring, MaterialTheme.shapes.medium)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = onMenu?.let { stringResource(R.string.display_look_change) },
                onLongClick = onMenu,
                onClick = { onApply(style) }
            )
            .semantics { selected = isShown }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // A taste of the look, which says nothing to a screen reader.
        Text(
            text = stringResource(R.string.reader_display_settings_symbol),
            style = MaterialTheme.typography.titleLarge,
            fontFamily = style.font.family(),
            color = Color(style.textColor),
            modifier = Modifier.clearAndSetSemantics {}
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = Color(style.textColor),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SaveCard(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(min = 96.dp)
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .combinedClickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
        Text(stringResource(R.string.display_look_save), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun LookMenu(
    name: String,
    onUpdate: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                TextButton(onClick = onUpdate) { Text(stringResource(R.string.display_look_update)) }
                TextButton(onClick = onRename) { Text(stringResource(R.string.display_look_rename)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.display_look_delete)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun NameDialog(oldName: String, taken: List<String>, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(oldName) }
    val wanted = name.trim()
    val isTaken = wanted in taken
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (oldName.isEmpty()) R.string.display_look_save_title else R.string.display_look_rename_title
                )
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.display_look_name)) },
                supportingText = {
                    Text(
                        stringResource(
                            if (isTaken) R.string.display_look_name_taken else R.string.display_look_name_help
                        )
                    )
                },
                isError = isTaken,
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(wanted) }, enabled = wanted.isNotEmpty() && !isTaken) {
                Text(stringResource(R.string.edit_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

internal fun ReaderFont.family(): FontFamily? = when (this) {
    ReaderFont.PUBLISHER_DEFAULT -> null
    ReaderFont.SERIF -> FontFamily.Serif
    ReaderFont.SANS_SERIF -> FontFamily.SansSerif
}

@StringRes
private fun BuiltInLook.label(): Int = when (this) {
    BuiltInLook.PAPERBACK -> R.string.display_look_paperback
    BuiltInLook.MIDNIGHT -> R.string.display_look_midnight
    BuiltInLook.LARGE_PRINT -> R.string.display_look_large_print
    BuiltInLook.SLATE -> R.string.display_look_slate
}

@StringRes
private fun ReaderTheme.label(): Int = when (this) {
    ReaderTheme.AUTO -> R.string.display_theme_auto
    ReaderTheme.DAY -> R.string.display_theme_day
    ReaderTheme.SEPIA -> R.string.display_theme_sepia
    ReaderTheme.NIGHT -> R.string.display_theme_night
    ReaderTheme.CUSTOM -> R.string.display_theme_custom
}
