package com.mowtiie.spinebound.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow

// Every top app bar title is serif.
@Composable
fun AppBarTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = 1
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = style,
        fontFamily = FontFamily.Serif,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}
