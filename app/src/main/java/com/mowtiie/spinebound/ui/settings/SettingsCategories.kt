package com.mowtiie.spinebound.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R

enum class SettingsCategory(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    APPEARANCE(R.string.settings_appearance, R.drawable.ic_light_mode),
    READING(R.string.settings_reading, R.drawable.ic_format_align_left),
    LIBRARY(R.string.settings_library, R.drawable.ic_local_library),
    BACKUP(R.string.settings_backup, R.drawable.ic_download),
    SECURITY(R.string.settings_security, R.drawable.ic_lock),
    ABOUT(R.string.settings_about, R.drawable.ic_info)
}

// One line for each category saying how it is set now.
@Composable
internal fun categorySummaries(uiState: SettingsUiState, version: String): Map<SettingsCategory, String> {
    val app = uiState.app
    val backup = uiState.autoBackup.settings
    return mapOf(
        SettingsCategory.APPEARANCE to if (app.dynamicColor) {
            stringResource(R.string.settings_summary_dynamic, stringResource(app.themeMode.label()))
        } else {
            stringResource(
                R.string.settings_summary_contrast,
                stringResource(app.themeMode.label()),
                stringResource(app.contrastLevel.label()).lowercase()
            )
        },
        SettingsCategory.READING to stringResource(
            R.string.settings_summary_reading,
            stringResource(uiState.reader.theme.label()),
            stringResource(uiState.reader.font.label())
        ),
        SettingsCategory.LIBRARY to if (uiState.folderCount == 0) {
            stringResource(R.string.settings_summary_no_folders)
        } else {
            pluralStringResource(R.plurals.settings_summary_folders, uiState.folderCount, uiState.folderCount)
        },
        SettingsCategory.BACKUP to if (backup.isEnabled) {
            stringResource(R.string.settings_summary_backup_on, stringResource(backup.frequency.label()))
        } else {
            stringResource(R.string.settings_summary_backup_off)
        },
        SettingsCategory.SECURITY to stringResource(
            when {
                app.appLock && app.blockScreenshots -> R.string.settings_summary_lock_and_block
                app.appLock -> R.string.settings_summary_lock
                app.blockScreenshots -> R.string.settings_summary_block
                else -> R.string.settings_summary_security_off
            }
        ),
        SettingsCategory.ABOUT to stringResource(R.string.settings_summary_version, version)
    )
}

// The list side of the wide layout: the chosen category's settings show beside it.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CategoryList(
    selected: SettingsCategory,
    summaries: Map<SettingsCategory, String>,
    onSelected: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .selectableGroup()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        SettingsCategory.entries.forEachIndexed { index, category ->
            ListItem(
                selected = category == selected,
                onClick = { onSelected(category) },
                modifier = Modifier.fillMaxWidth(),
                shapes = ListItemDefaults.segmentedShapes(index, SettingsCategory.entries.size),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                leadingContent = { Icon(painterResource(category.icon), contentDescription = null) },
                supportingContent = { Text(summaries.getValue(category)) }
            ) { Text(stringResource(category.title)) }
        }
    }
}
