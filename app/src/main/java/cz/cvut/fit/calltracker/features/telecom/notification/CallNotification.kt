package cz.cvut.fit.calltracker.features.telecom.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.ui.IncomingCallActivity
import cz.cvut.fit.calltracker.features.telecom.ui.OngoingCallActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallNotification @Inject constructor(
    @ApplicationContext private val context: Context,
    private val callSessionManager: CallSessionManager
) {

    enum class IncomingStyle {
        HEADS_UP,
        SILENT
    }

    private val notificationManager =
        context.getSystemService(NotificationManager::class.java)

    init {
        createChannels()
    }

    fun showIncoming(style: IncomingStyle) {
        val state = callSessionManager.state.value
        val call = state.incomingCall ?: return

        val channelId = when (style) {
            IncomingStyle.HEADS_UP -> CHANNEL_INCOMING_HEADS_UP
            IncomingStyle.SILENT -> CHANNEL_INCOMING_SILENT
        }

        val priority = when (style) {
            IncomingStyle.HEADS_UP -> NotificationCompat.PRIORITY_HIGH
            IncomingStyle.SILENT -> NotificationCompat.PRIORITY_DEFAULT
        }

        val notification =
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.sym_call_incoming)
                .setContentTitle(call.title)
                .setContentText(call.statusLabel)
                .setPriority(priority)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setAutoCancel(false)
                .setContentIntent(incomingContentIntent())
                .addAction(
                    android.R.drawable.sym_action_call,
                    "Answer",
                    CallActionIntents.answer(context, call.id)
                )
                .addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Decline",
                    CallActionIntents.decline(context, call.id)
                )
                .build()

        notificationManager.notify(NOTIFICATION_INCOMING, notification)
    }

    fun showOngoing() {
        val state = callSessionManager.state.value
        val call = state.primaryCall ?: return

        val notification =
            NotificationCompat.Builder(context, CHANNEL_ONGOING)
                .setSmallIcon(android.R.drawable.sym_call_outgoing)
                .setContentTitle(call.title)
                .setContentText(call.statusLabel)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(ongoingContentIntent())
                .addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Hang up",
                    CallActionIntents.hangup(context, call.id)
                )
                .build()

        notificationManager.notify(NOTIFICATION_ONGOING, notification)
    }

    fun cancelIncoming() {
        notificationManager.cancel(NOTIFICATION_INCOMING)
    }

    fun cancelOngoing() {
        notificationManager.cancel(NOTIFICATION_ONGOING)
    }

    private fun incomingContentIntent(): PendingIntent {
        val intent = Intent(context, IncomingCallActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }

        return PendingIntent.getActivity(
            context,
            2001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ongoingContentIntent(): PendingIntent {
        val intent = Intent(context, OngoingCallActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }

        return PendingIntent.getActivity(
            context,
            2002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val incomingHeadsUpChannel = NotificationChannel(
            CHANNEL_INCOMING_HEADS_UP,
            "Incoming Calls",
            NotificationManager.IMPORTANCE_HIGH
        )

        val incomingSilentChannel = NotificationChannel(
            CHANNEL_INCOMING_SILENT,
            "Incoming Calls Full Screen",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val ongoingChannel = NotificationChannel(
            CHANNEL_ONGOING,
            "Ongoing Calls",
            NotificationManager.IMPORTANCE_LOW
        )

        notificationManager.createNotificationChannel(incomingHeadsUpChannel)
        notificationManager.createNotificationChannel(incomingSilentChannel)
        notificationManager.createNotificationChannel(ongoingChannel)
    }

    companion object {
        const val CHANNEL_INCOMING_HEADS_UP = "incoming_calls_heads_up"
        const val CHANNEL_INCOMING_SILENT = "incoming_calls_silent"
        const val CHANNEL_ONGOING = "ongoing_calls"

        const val NOTIFICATION_INCOMING = 1001
        const val NOTIFICATION_ONGOING = 1002
    }
}