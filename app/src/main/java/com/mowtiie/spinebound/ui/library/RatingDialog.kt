package com.mowtiie.spinebound.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.RatingStars

// One rating for every selected book, or none for all of them.
@Composable
internal fun RatingDialog(onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var rating by rememberSaveable { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_rating_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RatingStars(rating, onRatingSelected = { rating = it })
                TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.library_rating_clear)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(rating) }, enabled = rating != null) {
                Text(stringResource(R.string.library_rating_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
