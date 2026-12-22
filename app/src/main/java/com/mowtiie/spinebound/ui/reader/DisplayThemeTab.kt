package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderTheme
import com.mowtiie.spinebound.ui.components.SectionTitle

@Composable
internal fun ThemeTab(settings: ReaderSettings, actions: DisplayActions) {
    TabColumn(actions) {
        SectionTitle(R.string.display_theme)
        ConnectedButtons(ReaderTheme.entries, settings.theme, actions.onThemeSelected) {
            Text(stringResource(it.label()))
        }
    }
}

@StringRes
private fun ReaderTheme.label(): Int = when (this) {
    ReaderTheme.AUTO -> R.string.display_theme_auto
    ReaderTheme.DAY -> R.string.display_theme_day
    ReaderTheme.SEPIA -> R.string.display_theme_sepia
    ReaderTheme.NIGHT -> R.string.display_theme_night
}
