package com.mowtiie.spinebound.ui.components

import android.content.res.Resources
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.ImportSummary

// What adding or checking for books came to, for a snackbar.
fun ImportSummary.message(resources: Resources): String = listOfNotNull(
    booksMessage(resources),
    skipped.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.library_summary_skipped, it, it) },
    failed.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.library_summary_failed, it, it) },
    resources.getString(R.string.library_summary_limit).takeIf { limitReached },
    resources.getString(R.string.library_summary_folder_failed).takeIf { folderFailed }
).joinToString(" · ")

private fun ImportSummary.booksMessage(resources: Resources): String? {
    val addedText = added.takeIf { it > 0 }
        ?.let { resources.getQuantityString(R.plurals.library_summary_added, it, it) }
    return when {
        found == 0 -> addedText
        addedText == null -> resources.getString(R.string.library_summary_found, found)
        else -> resources.getString(R.string.library_summary_added_and_found, addedText, found)
    }
}
