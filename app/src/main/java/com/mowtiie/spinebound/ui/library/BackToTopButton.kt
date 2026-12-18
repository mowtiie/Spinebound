package com.mowtiie.spinebound.ui.library

import android.content.res.Configuration
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.Tooltip
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BackToTopButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.library_back_to_top)
    Tooltip(label, modifier) {
        SmallFloatingActionButton(
            onClick = onClick,
            modifier = Modifier.animateFloatingActionButton(visible, Alignment.BottomEnd),
            // Not the primary container of the add button beside it.
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        ) {
            Icon(painterResource(R.drawable.ic_arrow_upward), contentDescription = label)
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackToTopButtonPreview() {
    SpineboundTheme(dynamicColor = false) {
        BackToTopButton(visible = true, onClick = {})
    }
}
