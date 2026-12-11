package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.MAX_RATING
import com.mowtiie.spinebound.domain.model.MIN_RATING

// Five stars to tap. Tapping the star of the current rating takes the rating away.
@Composable
fun RatingStars(rating: Int?, onRatingSelected: (Int?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        (MIN_RATING..MAX_RATING).forEach { star ->
            val isFilled = rating != null && star <= rating
            IconButton(
                onClick = { onRatingSelected(if (star == rating) null else star) },
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    selected = star == rating
                }
            ) {
                Icon(
                    painter = painterResource(if (isFilled) R.drawable.ic_star_filled else R.drawable.ic_star),
                    contentDescription = pluralStringResource(R.plurals.library_rating_stars, star, star),
                    tint = if (isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

// A rating to read: one star and the number.
@Composable
fun RatingLabel(rating: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_star_filled),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.library_book_rating, rating),
            modifier = Modifier.padding(start = 4.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
