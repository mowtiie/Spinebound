package com.mowtiie.spinebound.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ToolbarItem

@get:StringRes
val ToolbarItem.title: Int
    get() = when (this) {
        ToolbarItem.CONTENTS -> R.string.reader_chapters
        ToolbarItem.BOOKMARK -> R.string.action_bookmark
        ToolbarItem.SEARCH -> R.string.reader_search
        ToolbarItem.DISPLAY_SETTINGS -> R.string.reader_display_settings
        ToolbarItem.DAY_NIGHT -> R.string.action_day_night
        ToolbarItem.BOOK_DETAILS -> R.string.reader_book_info
        ToolbarItem.ROTATE -> R.string.reader_rotate
        ToolbarItem.AUTO_SCROLL -> R.string.auto_scroll_start
        ToolbarItem.READ_ALOUD -> R.string.read_aloud
    }

// Display settings are the letters "Aa", which are not a drawing.
@get:DrawableRes
private val ToolbarItem.drawable: Int?
    get() = when (this) {
        ToolbarItem.CONTENTS -> R.drawable.ic_list
        ToolbarItem.BOOKMARK -> R.drawable.ic_bookmark
        ToolbarItem.SEARCH -> R.drawable.ic_search
        ToolbarItem.DISPLAY_SETTINGS -> null
        ToolbarItem.DAY_NIGHT -> R.drawable.ic_dark_mode
        ToolbarItem.BOOK_DETAILS -> R.drawable.ic_info
        ToolbarItem.ROTATE -> R.drawable.ic_screen_rotation
        ToolbarItem.AUTO_SCROLL -> R.drawable.ic_auto_scroll
        ToolbarItem.READ_ALOUD -> R.drawable.ic_text_to_speech
    }

// Beside the item's name, so it says nothing itself.
@Composable
fun ToolbarItemIcon(item: ToolbarItem, modifier: Modifier = Modifier) {
    val drawable = item.drawable
    if (drawable != null) {
        Icon(painterResource(drawable), contentDescription = null, modifier = modifier)
    } else {
        Text(
            text = stringResource(R.string.reader_display_settings_symbol),
            modifier = modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelLarge
        )
    }
}
