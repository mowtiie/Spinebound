package com.mowtiie.spinebound.data.readaloud

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

// Keeps reading going with the screen off or in another app.
interface ReadAloudHost {
    fun show()
}

class ServiceReadAloudHost @Inject constructor(@param:ApplicationContext private val context: Context) :
    ReadAloudHost {
    override fun show() {
        // Refused if the app was left while the engine was starting; reading then goes on without a notification.
        runCatching { context.startService(Intent(context, ReadAloudService::class.java)) }
    }
}
