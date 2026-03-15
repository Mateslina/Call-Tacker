package cz.cvut.fit.calltracker.features.telecom.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType
import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.notification.IncomingCallRinger
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {

    @Inject lateinit var callController: CallController
    @Inject lateinit var callAudioController: CallAudioController
    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var incomingCallRinger: IncomingCallRinger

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

            ACTION_SILENCE -> {
                incomingCallRinger.silence()
                callController.silenceRinger()
            }

            ACTION_TOGGLE_MUTE -> {
                val state = callSessionManager.state.value
                val newMuted = !state.isMuted

                callAudioController.setMuted(newMuted)
                callSessionManager.updateAudioState(
                    isMuted = newMuted,
                    isSpeakerOn = state.isSpeakerOn
                )
            }

            ACTION_TOGGLE_SPEAKER -> {
                val state = callSessionManager.state.value
                val enableSpeaker = state.currentAudioRoute?.type != AudioRouteType.SPEAKER

                callAudioController.setSpeakerOn(enableSpeaker)
                callSessionManager.updateAudioState(
                    isMuted = state.isMuted,
                    isSpeakerOn = enableSpeaker
                )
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

        const val ACTION_SILENCE =
            "cz.cvut.fit.calltracker.telecom.ACTION_SILENCE"

        const val ACTION_TOGGLE_MUTE =
            "cz.cvut.fit.calltracker.telecom.ACTION_TOGGLE_MUTE"

        const val ACTION_TOGGLE_SPEAKER =
            "cz.cvut.fit.calltracker.telecom.ACTION_TOGGLE_SPEAKER"
    }
}