package cz.cvut.fit.calltracker.features.telecom.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {

    @Inject lateinit var callController: CallController

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {

            ACTION_ANSWER -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.answer(callId)
                } else {
                    callController.answer()
                }
            }

            ACTION_DECLINE -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.decline(callId)
                } else {
                    callController.decline()
                }
            }

            ACTION_HANGUP -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.disconnect(callId)
                } else {
                    callController.disconnect()
                }
            }

            ACTION_HOLD -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.hold(callId)
                } else {
                    callController.hold()
                }
            }

            ACTION_UNHOLD -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.unhold(callId)
                } else {
                    callController.unhold()
                }
            }

            ACTION_MERGE -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.mergeConference(callId)
                } else {
                    callController.mergeConference()
                }
            }

            ACTION_SWAP -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID)
                if (callId != null) {
                    callController.swapConference(callId)
                } else {
                    callController.swapConference()
                }
            }
        }
    }

    companion object {

        const val EXTRA_CALL_ID = "extra_call_id"

        const val ACTION_ANSWER =
            "cz.cvut.fit.calltracker.telecom.ACTION_ANSWER"

        const val ACTION_DECLINE =
            "cz.cvut.fit.calltracker.telecom.ACTION_DECLINE"

        const val ACTION_HANGUP =
            "cz.cvut.fit.calltracker.telecom.ACTION_HANGUP"

        const val ACTION_HOLD =
            "cz.cvut.fit.calltracker.telecom.ACTION_HOLD"

        const val ACTION_UNHOLD =
            "cz.cvut.fit.calltracker.telecom.ACTION_UNHOLD"

        const val ACTION_MERGE =
            "cz.cvut.fit.calltracker.telecom.ACTION_MERGE"

        const val ACTION_SWAP =
            "cz.cvut.fit.calltracker.telecom.ACTION_SWAP"
    }
}