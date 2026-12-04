package com.mowtiie.spinebound.ui.crash

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mowtiie.spinebound.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CrashReportRoute(viewModel: CrashReportViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let { viewModel.onExportChosen(it.toString()) }
    }
    LaunchedEffect(uiState.notice) {
        val message = when (uiState.notice) {
            null -> return@LaunchedEffect
            CrashNotice.COPIED -> R.string.crash_copied
            CrashNotice.SAVED -> R.string.crash_saved
            CrashNotice.SAVE_FAILED -> R.string.crash_save_failed
        }
        Toast.makeText(context, resources.getString(message), Toast.LENGTH_SHORT).show()
        viewModel.onNoticeShown()
    }

    val report = uiState.report ?: return
    CrashReportDialog(
        report = report,
        isShowingReport = uiState.isShowingReport,
        onCopyClick = {
            copy(context, resources.getString(R.string.crash_clip_label), report)
            viewModel.onCopied()
        },
        onExportClick = {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            exporter.launch("spinebound_crash_$stamp.txt")
        },
        onShowReportClick = viewModel::onShowReportToggled,
        onDismiss = viewModel::onDismissed
    )
}

private fun copy(context: Context, label: String, report: String) {
    val clip = ClipData.newPlainText(label, report)
    // Keeps Android from showing the report in its "copied" preview.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
