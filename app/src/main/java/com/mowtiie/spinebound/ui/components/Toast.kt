package com.mowtiie.spinebound.ui.components

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes

// For a short confirmation with nothing to do about it. Anything with an action, and any failure, is a snackbar.
internal fun Context.toast(@StringRes message: Int) = toast(getString(message))

internal fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
