package com.mowtiie.spinebound.ui.reader

import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ReaderSettings
import com.mowtiie.spinebound.domain.model.ReaderValue
import com.mowtiie.spinebound.domain.model.ReadingMode
import com.mowtiie.spinebound.domain.model.SettingsGroup
import com.mowtiie.spinebound.ui.components.SectionTitle

private val MARGIN_FIELDS = listOf(ReaderValue.SIDE_MARGIN, ReaderValue.VERTICAL_MARGIN)

@Composable
internal fun LayoutTab(settings: ReaderSettings, actions: DisplayActions) {
    var isTyping by rememberSaveable { mutableStateOf(false) }
    TabColumn(actions) {
        GroupHeading(R.string.display_margins, settings, SettingsGroup.MARGINS, actions) {
            TypingButton(isTyping) { isTyping = it }
        }
        ValueFields(MARGIN_FIELDS, settings, isTyping, actions.onValueChanged)

        SectionDivider()
        SectionTitle(R.string.display_page_turning)
        ConnectedButtons(ReadingMode.entries, settings.readingMode, actions.onReadingModeSelected) {
            Text(stringResource(it.label()))
        }
    }
}

@StringRes
private fun ReadingMode.label(): Int = when (this) {
    ReadingMode.PAGINATED -> R.string.display_paginated
    ReadingMode.SCROLL -> R.string.display_scroll
}
