package com.mowtiie.spinebound.ui.settings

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
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R

enum class SettingsCategory(@param:StringRes val title: Int) {
    APPEARANCE(R.string.settings_appearance),
    READING(R.string.settings_reading),
    LIBRARY(R.string.settings_library),
    BACKUP(R.string.settings_backup),
    ABOUT(R.string.settings_about)
}

// The list side of the wide layout: the chosen category's settings show beside it.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CategoryList(
    selected: SettingsCategory,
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
                )
            ) { Text(stringResource(category.title)) }
        }
    }
}
