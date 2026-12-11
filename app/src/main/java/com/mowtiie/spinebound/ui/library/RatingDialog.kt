package com.mowtiie.spinebound.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.RatingStars

// One rating for every selected book, or none for all of them. Its title says how many.
@Composable
internal fun RatingDialog(count: Int, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var rating by rememberSaveable { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.library_rating_title, count, count)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                RatingStars(rating, onRatingSelected = { rating = it })
            }
        },
        // Clear is the neutral button, at the start; the dialog has no slot of its own for it.
        confirmButton = {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.library_rating_clear)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = { onSave(rating) }, enabled = rating != null) {
                    Text(stringResource(R.string.library_rating_save))
                }
            }
        }
    )
}
