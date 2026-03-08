package cz.cvut.fit.calltracker.core.telecom.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import cz.cvut.fit.calltracker.core.di.CallReceiverEntryPoint
import cz.cvut.fit.calltracker.core.telecom.ui.OngoingCallActivity

class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            CallReceiverEntryPoint::class.java
        )

        val callController = entryPoint.callController()
        val callNotification = entryPoint.callNotification()

        when (intent?.action) {
            Actions.ANSWER -> {
                callController.answer()
                callNotification.cancelIncoming()

                context.startActivity(
                    Intent(context, OngoingCallActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                    }
                )
            }

            Actions.DECLINE -> {
                callController.decline()
                callNotification.cancelIncoming()
            }

            Actions.HANGUP -> {
                callController.disconnect()
                callNotification.cancelOngoing()
            }
        }
    }

    object Actions {
        const val ANSWER = "cz.cvut.fit.calltracker.ACTION_ANSWER"
        const val DECLINE = "cz.cvut.fit.calltracker.ACTION_DECLINE"
        const val HANGUP = "cz.cvut.fit.calltracker.ACTION_HANGUP"
    }
}