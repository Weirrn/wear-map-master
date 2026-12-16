package com.stillecho.wearmap.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.stillecho.wearmap.MainActivity
import com.stillecho.wearmap.R

class TrackingForegroundService : Service() {
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: getString(R.string.tracking_notification_title)
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: getString(R.string.tracking_notification_text)
        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ongoing)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        val status = Status.Builder()
            .addTemplate("#activity#")
            .addPart("activity", Status.TextPart("$title · $text"))
            .build()
        OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, notificationBuilder)
            .setStaticIcon(R.drawable.ic_ongoing)
            .setTouchIntent(openAppIntent)
            .setStatus(status)
            .build()
            .apply(applicationContext)

        startForeground(NOTIFICATION_ID, notificationBuilder.build())
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.stillecho.wearmap.action.START_JOURNEY"
        const val ACTION_STOP = "com.stillecho.wearmap.action.STOP_TRACKING"
        const val EXTRA_TITLE = "com.stillecho.wearmap.extra.TITLE"
        const val EXTRA_TEXT = "com.stillecho.wearmap.extra.TEXT"
        private const val CHANNEL_ID = "location_tracking"
        private const val NOTIFICATION_ID = 1001
    }
}
