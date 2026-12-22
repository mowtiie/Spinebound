package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.ui.components.SectionTitle
import com.mowtiie.spinebound.ui.components.TooltipIconButton

internal const val LARGE_FONT_SCALE = 1.3f

// Short of the whole screen, so the sheet never reaches under the status bar.
internal const val SHEET_HEIGHT = 0.92f

private enum class DisplayTab(@param:StringRes val label: Int) {
    THEME(R.string.display_theme),
    TEXT(R.string.display_tab_text),
    LAYOUT(R.string.display_layout)
}

@Composable
internal fun DisplaySettings(
    settings: ReaderSettings,
    textColor: Int,
    pageColor: Int,
    status: StatusReading,
    actions: DisplayActions,
    modifier: Modifier = Modifier,
    heightFraction: Float = SHEET_HEIGHT
) {
    var tab by rememberSaveable { mutableStateOf(DisplayTab.THEME) }
    // As tall for every tab, so changing tabs never moves the sheet.
    Column(modifier.fillMaxWidth().fillMaxHeight(heightFraction)) {
        PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
            DisplayTab.entries.forEach {
                Tab(selected = it == tab, onClick = { tab = it }, text = { Text(stringResource(it.label)) })
            }
        }
        // Keeps each tab's scroll position and typing mode while another is shown.
        val tabStates = rememberSaveableStateHolder()
        tabStates.SaveableStateProvider(tab) {
            when (tab) {
                DisplayTab.THEME -> ThemeTab(settings, textColor, pageColor, actions)
                DisplayTab.TEXT -> TextTab(settings, actions)
                DisplayTab.LAYOUT -> LayoutTab(settings, textColor, pageColor, status, actions)
            }
        }
    }
}

// Each tab scrolls by itself, so each keeps its own place.
@Composable
internal fun TabColumn(actions: DisplayActions, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
        SectionDivider()
        OutlinedButton(
            onClick = actions.onReset,
            modifier = Modifier.fillMaxWidth(),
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

// A heading with what can be done to everything under it.
@Composable
internal fun GroupHeading(
    @StringRes title: Int,
    settings: ReaderSettings,
    group: SettingsGroup,
    actions: DisplayActions,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(title, Modifier.weight(1f))
        if (settings.isChanged(group)) {
            TooltipIconButton(
                icon = R.drawable.ic_undo,
                label = stringResource(R.string.display_reset_group, stringResource(title)),
                onClick = { actions.onGroupReset(group) }
            )
        }
        trailing()
    }
}

@Composable
internal fun SwitchRow(@StringRes label: Int, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChanged)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 16.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun SectionDivider() {
    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

// Connected button group: segmented buttons are deprecated in Expressive.
@Composable
internal fun <T> ConnectedButtons(
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    label: @Composable (T) -> Unit
) {
    // With a large font the words no longer fit side by side, and would break apart.
    val isLargeFont = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    FlowRow(
        maxItemsInEachRow = if (isLargeFont) 2 else Int.MAX_VALUE,
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelected(option) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
            ) {
                label(option)
            }
        }
    }
}
