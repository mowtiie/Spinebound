package com.mowtiie.spinebound.data.readaloud

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.mowtiie.spinebound.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// Media3's own, so that a notification left behind is the one replaced.
private const val NOTIFICATION_ID = DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID
private val STOP = SessionCommand("com.mowtiie.spinebound.action.STOP_READING", Bundle.EMPTY)

// The notification, lock screen and headset buttons of the book being read aloud.
@AndroidEntryPoint
class ReadAloudService : MediaSessionService() {
    @Inject
    lateinit var controller: ReadAloudController

    private var session: MediaSession? = null

    // Immediate, so that the session is released before the player behind it is closed.
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            var wasReading = false
            controller.speech.collect { speech ->
                release()
                val player = speech?.player
                if (player == null) {
                    // Only as a reading ends. Stopping here before onStartCommand has answered a start from a media
                    // button would crash.
                    if (wasReading) stopSelf()
                    wasReading = false
                } else {
                    wasReading = true
                    session = MediaSession.Builder(this@ReadAloudService, player)
                        .setCallback(StopCallback())
                        .setMediaButtonPreferences(listOf(stopButton()))
                        .apply { openApp()?.let(::setSessionActivity) }
                        .build()
                        .also(::addSession)
                }
            }
        }
    }

    // A button that arrives with nothing to read comes from a notification left by a process that has died.
    // Its press started this as a foreground service, which Android requires to show something.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (controller.speech.value != null) return super.onStartCommand(intent, flags, startId)
        if (intent?.action == Intent.ACTION_MEDIA_BUTTON) showAndRemoveNotification()
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        stopSelf()
        return START_NOT_STICKY
    }

    private fun showAndRemoveNotification() {
        val channel = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, getString(R.string.read_aloud), NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.app_name))
            .build()
        startForeground(NOTIFICATION_ID, notification)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun stopButton() = CommandButton.Builder(CommandButton.ICON_STOP)
        .setSessionCommand(STOP)
        .setDisplayName(getString(R.string.read_aloud_stop))
        .build()

    private inner class StopCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(STOP).build()
            )
            .build()

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            this@ReadAloudService.controller.stop()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    // Swiping the app away stops the reading.
    override fun onTaskRemoved(rootIntent: Intent?) {
        controller.stop()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        release()
        super.onDestroy()
    }

    private fun release() {
        session?.let {
            removeSession(it)
            it.release()
        }
        session = null
    }

    // Tapping the notification comes back to the app as it was left.
    private fun openApp() = packageManager.getLaunchIntentForPackage(packageName)?.let {
        PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
    }
}
