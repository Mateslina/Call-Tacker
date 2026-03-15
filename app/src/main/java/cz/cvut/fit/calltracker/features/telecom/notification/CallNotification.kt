package cz.cvut.fit.calltracker.features.telecom.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType
import cz.cvut.fit.calltracker.features.telecom.session.CallItemUiState
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallStatus
import cz.cvut.fit.calltracker.features.telecom.session.CallUiState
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

    enum class OngoingStyle {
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

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(call.title)
            .setContentText(buildIncomingText(call, state))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildIncomingExpandedText(call, state)
                )
            )
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(false)
            .setAutoCancel(false)
            .setContentIntent(incomingContentIntent())
            .addAction(
                android.R.drawable.ic_lock_silent_mode,
                "Silence",
                CallActionIntents.silence(context)
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Decline",
                CallActionIntents.decline(context, call.id)
            )
            .addAction(
                android.R.drawable.sym_action_call,
                "Answer",
                CallActionIntents.answer(context, call.id)
            )
            .build()

        notificationManager.notify(NOTIFICATION_INCOMING, notification)
    }

    fun showOngoing(style: OngoingStyle) {
        val state = callSessionManager.state.value
        val call = state.primaryCall ?: return

        val otherCalls = state.calls.filter {
            it.id != call.id && it.status != CallStatus.Disconnected
        }

        val channelId = when (style) {
            OngoingStyle.HEADS_UP -> CHANNEL_ONGOING_HEADS_UP
            OngoingStyle.SILENT -> CHANNEL_ONGOING_SILENT
        }

        val priority = when (style) {
            OngoingStyle.HEADS_UP -> NotificationCompat.PRIORITY_HIGH
            OngoingStyle.SILENT -> NotificationCompat.PRIORITY_DEFAULT
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.sym_call_outgoing)
            .setContentTitle(call.title)
            .setContentText(buildOngoingText(call, state, otherCalls.size))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildOngoingExpandedText(call, state, otherCalls)
                )
            )
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(priority)
            .setContentIntent(ongoingContentIntent())

        addOngoingActions(
            builder = builder,
            call = call,
            state = state,
            otherCalls = otherCalls
        )

        if (call.status == CallStatus.Active && !call.isOnHold) {
            wallClockStartedAt(call.connectedAtElapsedRealtime)?.let { startedAt ->
                builder
                    .setWhen(startedAt)
                    .setUsesChronometer(true)
                    .setShowWhen(true)
            }
        } else {
            builder.setUsesChronometer(false)
        }

        notificationManager.notify(NOTIFICATION_ONGOING, builder.build())
    }

    fun cancelIncoming() {
        notificationManager.cancel(NOTIFICATION_INCOMING)
    }

    fun cancelOngoing() {
        notificationManager.cancel(NOTIFICATION_ONGOING)
    }

    private fun addOngoingActions(
        builder: NotificationCompat.Builder,
        call: CallItemUiState,
        state: CallUiState,
        otherCalls: List<CallItemUiState>
    ) {
        when {
            otherCalls.isNotEmpty() -> {
                builder.addAction(
                    android.R.drawable.ic_menu_rotate,
                    "Swap",
                    CallActionIntents.swap(context)
                )
                builder.addAction(
                    android.R.drawable.ic_menu_add,
                    "Merge",
                    CallActionIntents.merge(context)
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Hang up",
                    CallActionIntents.hangup(context, call.id)
                )
            }

            call.isOnHold -> {
                builder.addAction(
                    android.R.drawable.ic_media_play,
                    "Resume",
                    CallActionIntents.unhold(context, call.id)
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Hang up",
                    CallActionIntents.hangup(context, call.id)
                )
            }

            else -> {
                builder.addAction(
                    if (state.isMuted) {
                        android.R.drawable.ic_lock_silent_mode_off
                    } else {
                        android.R.drawable.ic_lock_silent_mode
                    },
                    if (state.isMuted) "Unmute" else "Mute",
                    CallActionIntents.toggleMute(context)
                )
                builder.addAction(
                    android.R.drawable.ic_btn_speak_now,
                    if (state.currentAudioRoute?.type == AudioRouteType.SPEAKER) {
                        "Phone"
                    } else {
                        "Speaker"
                    },
                    CallActionIntents.toggleSpeaker(context)
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Hang up",
                    CallActionIntents.hangup(context, call.id)
                )
            }
        }
    }

    private fun buildIncomingText(
        call: CallItemUiState,
        state: CallUiState
    ): String {
        val parts = mutableListOf<String>()

        call.subtitle?.takeIf { it.isNotBlank() }?.let(parts::add)
        parts += call.statusLabel

        state.primaryCall
            ?.takeIf { it.id != call.id }
            ?.let { parts += "Another call is already active" }

        return parts.joinToString(" • ")
    }

    private fun buildIncomingExpandedText(
        call: CallItemUiState,
        state: CallUiState
    ): String {
        val lines = mutableListOf<String>()

        lines += call.statusLabel

        call.subtitle?.takeIf { it.isNotBlank() }?.let(lines::add)

        state.primaryCall
            ?.takeIf { it.id != call.id }
            ?.let { other ->
                lines += "Other active call: ${other.title}"
                lines += other.statusLabel
            }

        return lines.joinToString("\n")
    }

    private fun buildOngoingText(
        call: CallItemUiState,
        state: CallUiState,
        otherCallCount: Int
    ): String {
        val parts = mutableListOf<String>()
        parts += baseOngoingStatus(call)

        if (state.isMuted) {
            parts += "Muted"
        }

        if (state.currentAudioRoute?.type == AudioRouteType.SPEAKER) {
            parts += "Speaker"
        }

        if (otherCallCount > 0) {
            parts += if (otherCallCount == 1) {
                "1 other call"
            } else {
                "$otherCallCount other calls"
            }
        }

        return parts.joinToString(" • ")
    }

    private fun buildOngoingExpandedText(
        call: CallItemUiState,
        state: CallUiState,
        otherCalls: List<CallItemUiState>
    ): String {
        val lines = mutableListOf<String>()
        lines += baseOngoingStatus(call)

        call.subtitle?.takeIf { it.isNotBlank() }?.let(lines::add)

        if (state.isMuted) {
            lines += "Muted"
        }

        state.currentAudioRoute?.label
            ?.takeIf { it.isNotBlank() }
            ?.let { lines += "Audio: $it" }

        otherCalls.forEach { other ->
            lines += "Other call: ${other.title} • ${baseOngoingStatus(other)}"
        }

        return lines.joinToString("\n")
    }

    private fun baseOngoingStatus(call: CallItemUiState): String {
        return when {
            call.isOnHold -> "On hold"
            call.status == CallStatus.Dialing -> "Calling…"
            call.status == CallStatus.Connecting -> "Connecting…"
            call.status == CallStatus.Active -> "Call in progress"
            else -> call.statusLabel
        }
    }

    private fun wallClockStartedAt(
        connectedAtElapsedRealtime: Long?
    ): Long? {
        val connectedAt = connectedAtElapsedRealtime ?: return null
        val duration = (SystemClock.elapsedRealtime() - connectedAt).coerceAtLeast(0L)
        return System.currentTimeMillis() - duration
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
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val incomingSilentChannel = NotificationChannel(
            CHANNEL_INCOMING_SILENT,
            "Incoming Calls Silent",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val ongoingHeadsUpChannel = NotificationChannel(
            CHANNEL_ONGOING_HEADS_UP,
            "Ongoing Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val ongoingSilentChannel = NotificationChannel(
            CHANNEL_ONGOING_SILENT,
            "Ongoing Calls Silent",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        notificationManager.createNotificationChannel(incomingHeadsUpChannel)
        notificationManager.createNotificationChannel(incomingSilentChannel)
        notificationManager.createNotificationChannel(ongoingHeadsUpChannel)
        notificationManager.createNotificationChannel(ongoingSilentChannel)
    }

    companion object {
        const val CHANNEL_INCOMING_HEADS_UP = "incoming_calls_heads_up"
        const val CHANNEL_INCOMING_SILENT = "incoming_calls_silent"
        const val CHANNEL_ONGOING_HEADS_UP = "ongoing_calls_heads_up"
        const val CHANNEL_ONGOING_SILENT = "ongoing_calls_silent"

        const val NOTIFICATION_INCOMING = 1001
        const val NOTIFICATION_ONGOING = 1002
    }
}