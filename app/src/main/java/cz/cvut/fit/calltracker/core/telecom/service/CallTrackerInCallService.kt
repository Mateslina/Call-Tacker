package cz.cvut.fit.calltracker.core.telecom.service

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import cz.cvut.fit.calltracker.core.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.core.telecom.ui.OngoingCallActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallTrackerInCallService : InCallService() {

    @Inject lateinit var callController: CallController
    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)

        callController.setCall(call)
        callSessionManager.onCallAdded(call)

        call.registerCallback(callCallback)

        callNotification.showIncoming()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)

        callController.clearCall()
        callSessionManager.onCallRemoved()

        callNotification.cancelIncoming()
        callNotification.cancelOngoing()
    }

    private val callCallback = object : Call.Callback() {

        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)

            callSessionManager.onCallStateChanged(call, state)

            when (state) {

                Call.STATE_RINGING -> {
                    callNotification.showIncoming()
                }

                Call.STATE_ACTIVE -> {
                    callNotification.cancelIncoming()
                    callNotification.showOngoing()

                    val intent = Intent(
                        this@CallTrackerInCallService,
                        OngoingCallActivity::class.java
                    ).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }

                    startActivity(intent)
                }

                Call.STATE_DISCONNECTED -> {
                    callNotification.cancelIncoming()
                    callNotification.cancelOngoing()
                }
            }
        }
    }
}