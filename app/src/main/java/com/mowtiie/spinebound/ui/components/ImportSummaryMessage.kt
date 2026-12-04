package com.mowtiie.spinebound.ui.components

import android.content.res.Resources
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ImportSummary

// What adding or checking for books came to, for a snackbar.
fun ImportSummary.message(resources: Resources): String = listOfNotNull(
    added.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.library_summary_added, it, it) },
    skipped.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.library_summary_skipped, it, it) },
    failed.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.library_summary_failed, it, it) },
    resources.getString(R.string.library_summary_limit).takeIf { limitReached },
    resources.getString(R.string.library_summary_folder_failed).takeIf { folderFailed }
).joinToString(" · ")
