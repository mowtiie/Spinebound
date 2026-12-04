package com.mowtiie.spinebound.ui.crash

import android.content.res.Configuration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.window.core.layout.WindowSizeClass
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.theme.SpineboundTheme

// Left only through its buttons, so that a stray tap or Back does not throw the report away.
@Composable
fun CrashReportDialog(
    report: String,
    isShowingReport: Boolean,
    onCopyClick: () -> Unit,
    onExportClick: () -> Unit,
    onShowReportClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // A short window, such as a phone in landscape, has no room for a fixed icon and title above the buttons.
    val isShort = !currentWindowAdaptiveInfoV2().windowSizeClass
        .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    val icon: @Composable () -> Unit = { Icon(painterResource(R.drawable.ic_warning), contentDescription = null) }
    val title: @Composable () -> Unit = { Text(stringResource(R.string.crash_title)) }
    AlertDialog(
        onDismissRequest = {},
        modifier = modifier,
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        icon = icon.takeUnless { isShort },
        title = title.takeUnless { isShort },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isShort) Text(stringResource(R.string.crash_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.crash_message))
                Button(onClick = onCopyClick, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.crash_copy))
                }
                OutlinedButton(onClick = onExportClick, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.crash_export))
                }
                TextButton(onClick = onShowReportClick, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (isShowingReport) R.string.crash_hide else R.string.crash_view))
                }
                if (isShowingReport) {
                    SelectionContainer {
                        Text(
                            text = report,
                            modifier = Modifier
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.crash_dismiss)) } }
    )
}

@Preview(name = "Short", widthDp = 800, heightDp = 360)
@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrashReportDialogPreview() {
    SpineboundTheme(dynamicColor = false) {
        CrashReportDialog(
            report = "java.lang.IllegalStateException\n\tat a.b.c(SourceFile:14)",
            isShowingReport = true,
            onCopyClick = {},
            onExportClick = {},
            onShowReportClick = {},
            onDismiss = {}
        )
    }
}
