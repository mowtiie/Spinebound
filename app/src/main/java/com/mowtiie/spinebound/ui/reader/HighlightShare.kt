package com.mowtiie.spinebound.ui.reader

import android.content.Context
import android.content.Intent

// The passage in quotes, the book it is from, then the reader's note, each left out when there is nothing to say.
internal fun shareText(passage: String, title: String, author: String?, note: String?): String {
    val book = listOfNotNull(title, author).filter { it.isNotBlank() }.joinToString(", ")
    return listOfNotNull("“$passage”", book.ifEmpty { null }, note?.trim()?.ifEmpty { null })
        .joinToString("\n\n")
}

internal fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
