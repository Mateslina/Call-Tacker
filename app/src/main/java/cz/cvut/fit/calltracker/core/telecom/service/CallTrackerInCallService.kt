package cz.cvut.fit.calltracker.core.telecom.service

import android.Manifest
import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService
import android.util.Log
import androidx.annotation.RequiresPermission
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import cz.cvut.fit.calltracker.core.telecom.events.CallEvent
import cz.cvut.fit.calltracker.core.telecom.events.CallEventBus
import cz.cvut.fit.calltracker.core.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.core.telecom.ui.OngoingCallActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class CallTrackerInCallService : InCallService() {

    //handles call state (answering, declining, ...)
    @Inject
    lateinit var callController: CallController
    @Inject
    lateinit var callEventBus: CallEventBus

    // scope that runs on cpu optimized threads and failure of a task doesn't cancel others
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // called whenever the call state changes
    private val callback = object : Call.Callback() {
        @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
        override fun onStateChanged(call: Call, state: Int) {
            val number = call.details.handle?.schemeSpecificPart
            Log.d("CALLTRACKER", "onStateChanged state=$state number=$number")
            // emits the call state to other parts of the app without depending on telecom api directly
            scope.launch { callEventBus.emit(CallEvent.CallStateChanged(number, state)) }

            // decide what to do depending on each call state
            when (state) {
                Call.STATE_RINGING -> {
                    callController.setCall(call)
                    CallNotification.showIncoming(this@CallTrackerInCallService, number)
                }

                Call.STATE_DIALING, Call.STATE_CONNECTING -> {
                    callController.setCall(call)
                    CallNotification.showOngoing(this@CallTrackerInCallService, number)
                }

                Call.STATE_ACTIVE -> {
                    callController.setCall(call)

                    CallNotification.cancelIncoming(this@CallTrackerInCallService)
                    CallNotification.showOngoing(this@CallTrackerInCallService, number)

                    // launch the ongoing call activity as a new task and as a singleton, provide it with tel num
                    val i = Intent(this@CallTrackerInCallService, OngoingCallActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(OngoingCallActivity.Companion.EXTRA_NUMBER, number)
                    }
                    startActivity(i)
                }

                Call.STATE_DISCONNECTED -> {
                    CallNotification.cancelOngoing(this@CallTrackerInCallService)
                }

                Call.STATE_AUDIO_PROCESSING -> {
                    TODO()
                }

                Call.STATE_DISCONNECTING -> {
                    TODO()
                }

                Call.STATE_HOLDING -> {
                    TODO()
                }

                Call.STATE_NEW -> {
                    TODO()
                }

                Call.STATE_PULLING_CALL -> {
                    TODO()
                }

                Call.STATE_SELECT_PHONE_ACCOUNT -> {
                    TODO()
                }

                Call.STATE_SIMULATED_RINGING -> {
                    TODO()
                }
            }
        }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)

        val number = call.details.handle?.schemeSpecificPart
        Log.e("CALLTRACKER", "onCallAdded state=${call.state} number=$number")

        call.registerCallback(callback)
        scope.launch { callEventBus.emit(CallEvent.CallAdded(number, call.state)) }

        // Initial state handling (some devices already have a state here)
        when (call.state) {
            Call.STATE_RINGING -> {
                callController.setCall(call)
                CallNotification.showIncoming(this, number)
            }
            Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_ACTIVE -> {
                callController.setCall(call)
                CallNotification.showOngoing(this, number)
            }

            Call.STATE_AUDIO_PROCESSING -> {
                TODO()
            }

            Call.STATE_DISCONNECTED -> {
                TODO()
            }

            Call.STATE_DISCONNECTING -> {
                TODO()
            }

            Call.STATE_HOLDING -> {
                TODO()
            }

            Call.STATE_NEW -> {
                TODO()
            }

            Call.STATE_PULLING_CALL -> {
                TODO()
            }

            Call.STATE_SELECT_PHONE_ACCOUNT -> {
                TODO()
            }

            Call.STATE_SIMULATED_RINGING -> {
                TODO()
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)

        val number = call.details.handle?.schemeSpecificPart
        Log.e("CALLTRACKER", "onCallRemoved number=$number")

        call.unregisterCallback(callback)

        callController.setCall(null)
        CallNotification.cancelAll(this)

        scope.launch { callEventBus.emit(CallEvent.CallRemoved(number)) }
    }
}