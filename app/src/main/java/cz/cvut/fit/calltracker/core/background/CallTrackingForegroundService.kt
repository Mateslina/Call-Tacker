package cz.cvut.fit.calltracker.core.background

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import cz.cvut.fit.calltracker.MainActivity
import cz.cvut.fit.calltracker.R
import cz.cvut.fit.calltracker.features.timetracking.CallTimeTrackingCoordinator
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitor
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallTrackingForegroundService : Service() {

    @Inject
    lateinit var callMonitor: CallMonitor

    @Inject
    lateinit var coordinator: CallTimeTrackingCoordinator

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startAsForeground()

        callMonitor.start()
        coordinator.start()
        coordinator.reconcileStateAfterMonitorStart()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        scheduleEligibilityCheckedRestart()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        callMonitor.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Automatic call tracking is active")
            .setContentText("CallTracker is keeping call monitoring alive in the background.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Call tracking",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps automatic call tracking active in the background"
        }
        manager.createNotificationChannel(channel)
    }

    private fun scheduleEligibilityCheckedRestart(delayMillis: Long = 1_500L) {
        val alarmManager = getSystemService(AlarmManager::class.java) ?: return

        val restartIntent = Intent(this, CallTrackingRestartReceiver::class.java)
        val restartPendingIntent = PendingIntent.getBroadcast(
            this,
            RESTART_REQUEST_CODE,
            restartIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAtMillis = SystemClock.elapsedRealtime() + delayMillis

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtMillis,
                restartPendingIntent
            )
        } else {
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtMillis,
                restartPendingIntent
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "call_tracking_service"
        private const val NOTIFICATION_ID = 1001
        private const val RESTART_REQUEST_CODE = 1002
    }
}
