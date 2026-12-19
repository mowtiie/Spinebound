package com.mowtiie.spinebound.ui.components

import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

// A publication date is a day, not a moment: it is kept as midnight UTC, and shown as that day wherever the device
// is.
fun formatPublishedDate(millis: Long): String = DateFormat.getDateInstance().apply {
    timeZone = TimeZone.getTimeZone("UTC")
}.format(Date(millis))
