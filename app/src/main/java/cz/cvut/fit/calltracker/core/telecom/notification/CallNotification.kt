package cz.cvut.fit.calltracker.core.telecom.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import cz.cvut.fit.calltracker.R
import cz.cvut.fit.calltracker.core.telecom.reciever.CallActionReceiver
import cz.cvut.fit.calltracker.core.telecom.ui.IncomingCallActivity
import cz.cvut.fit.calltracker.core.telecom.ui.OngoingCallActivity

object CallNotification {
    private const val CHANNEL_ID = "incoming_calls"

    private const val INCOMING_ID = 1001
    private const val ONGOING_ID = 1002

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    fun showIncoming(context: Context, number: String?) {
        ensureChannel(context)

        // defines the activity that will be launched when notification is clicked
        val fullScreenIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(IncomingCallActivity.Companion.EXTRA_NUMBER, number)
        }
        // enables the system to launch the activity through intent later
        val fullScreenPi = PendingIntent.getActivity(
            context,
            10,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // intents to call the actionReceiver actions
        val answerIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.Actions.ANSWER
        }
        val answerPi = PendingIntent.getBroadcast(
            context,
            11,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.Actions.DECLINE
        }
        val declinePi = PendingIntent.getBroadcast(
            context,
            12,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Incoming call"
        val text = number ?: "Unknown number"

        val allowFsi = FullScreenIntentGate.canUse(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // replace with phone icon
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(fullScreenPi)
            .addAction(0, "Decline", declinePi)
            .addAction(0, "Answer", answerPi)

        if (allowFsi) {
            builder.setFullScreenIntent(fullScreenPi, true)
        }

        NotificationManagerCompat.from(context).notify(INCOMING_ID, builder.build())
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    fun showOngoing(context: Context, number: String?) {
        ensureChannel(context)

        val openIntent = Intent(context, OngoingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(OngoingCallActivity.Companion.EXTRA_NUMBER, number)
        }
        val openPi = PendingIntent.getActivity(
            context,
            20,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangupIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.Actions.HANGUP
        }
        val hangupPi = PendingIntent.getBroadcast(
            context,
            21,
            hangupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // replace with phone icon
            .setContentTitle("Call in progress")
            .setContentText(number ?: "Unknown number")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openPi)
            .addAction(0, "Hang up", hangupPi)

        NotificationManagerCompat.from(context).notify(ONGOING_ID, builder.build())
    }

    fun cancelIncoming(context: Context) {
        NotificationManagerCompat.from(context).cancel(INCOMING_ID)
    }

    fun cancelOngoing(context: Context) {
        NotificationManagerCompat.from(context).cancel(ONGOING_ID)
    }

    fun cancelAll(context: Context) {
        cancelIncoming(context)
        cancelOngoing(context)
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val ch = NotificationChannel(
            CHANNEL_ID,
            "Incoming calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
            enableVibration(true)
        }

        nm.createNotificationChannel(ch)
    }
}