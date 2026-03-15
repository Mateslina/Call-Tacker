package cz.cvut.fit.calltracker.features.telecom.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import cz.cvut.fit.calltracker.features.telecom.receiver.CallActionReceiver

object CallActionIntents {

    fun answer(context: Context, callId: String?): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_ANSWER, callId)
    }

    fun decline(context: Context, callId: String?): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_DECLINE, callId)
    }

    fun hangup(context: Context, callId: String?): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_HANGUP, callId)
    }

    fun silence(context: Context): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_SILENCE, null)
    }

    fun toggleMute(context: Context): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_TOGGLE_MUTE, null)
    }

    fun toggleSpeaker(context: Context): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_TOGGLE_SPEAKER, null)
    }

    fun swap(context: Context): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_SWAP, null)
    }

    fun merge(context: Context): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_MERGE, null)
    }

    fun unhold(context: Context, callId: String?): PendingIntent {
        return pendingIntent(context, CallActionReceiver.ACTION_UNHOLD, callId)
    }

    private fun pendingIntent(
        context: Context,
        action: String,
        callId: String?
    ): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            if (callId != null) {
                putExtra(CallActionReceiver.EXTRA_CALL_ID, callId)
            }
        }

        return PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}