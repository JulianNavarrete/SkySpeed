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

class RecordingService : Service() {
    private val tracking get() = (application as SkySpeedApplication).tracking

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notifications = checkNotNull(getSystemService(NotificationManager::class.java))
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Recorridos", NotificationManager.IMPORTANCE_LOW))
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_navigation)
            .setContentTitle("SkySpeed · Recorrido en curso")
            .setContentText("Tocá para abrir el tablero.")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            if (!tracking.beginFromService()) stopSelf(startId)
        } catch (_: SecurityException) {
            tracking.startFailed()
            stopSelf(startId)
        } catch (_: IllegalStateException) {
            tracking.startFailed()
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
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
