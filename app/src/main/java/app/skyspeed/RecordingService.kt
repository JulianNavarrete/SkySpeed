package app.skyspeed

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class RecordingService : Service() {
    private val tracking get() = (application as SkySpeedApplication).tracking
    private var notificationUpdates: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            showRecordingNotification(tracking.language.value)
            if (!tracking.beginFromService()) {
                stopSelf(startId)
            } else if (notificationUpdates == null) {
                notificationUpdates = CoroutineScope(Dispatchers.Main.immediate).launch {
                    tracking.language.drop(1).collect(::showRecordingNotification)
                }
            }
        } catch (_: SecurityException) {
            tracking.startFailed()
            stopSelf(startId)
        } catch (_: IllegalStateException) {
            tracking.startFailed()
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun showRecordingNotification(language: AppLanguage) {
        val translations = language.resources(this)
        val notifications = checkNotNull(getSystemService(NotificationManager::class.java))
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, translations.getString(R.string.trip_notification_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_navigation)
            .setContentTitle(translations.getString(R.string.trip_notification_title))
            .setContentText(translations.getString(R.string.trip_notification_message))
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        notificationUpdates?.cancel()
        tracking.serviceStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private companion object {
        const val CHANNEL = "recording"
        const val NOTIFICATION_ID = 101
    }
}
