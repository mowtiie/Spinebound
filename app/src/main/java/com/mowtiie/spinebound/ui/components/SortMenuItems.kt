package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R

// The heading of a group in a menu.
@Composable
fun MenuHeading(title: Int) {
    Text(
        text = stringResource(title),
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

// The chosen one has a check, as in a group of radio buttons.
@Composable
fun SortItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        // Said to screen readers, as the check is only seen.
        modifier = Modifier.semantics {
            role = Role.RadioButton
            selected = isSelected
        },
        leadingIcon = {
            if (isSelected) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
        }
    )
}
