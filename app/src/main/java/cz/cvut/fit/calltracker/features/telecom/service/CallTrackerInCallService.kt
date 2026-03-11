package cz.cvut.fit.calltracker.features.telecom.service

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType
import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.features.telecom.audio.TelecomServiceBridge
import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.ui.OngoingCallActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallTrackerInCallService : InCallService() {

    @Inject lateinit var callController: CallController
    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification
    @Inject lateinit var telecomServiceBridge: TelecomServiceBridge
    @Inject lateinit var callAudioController: CallAudioController

    private var hasLaunchedOngoingScreen = false

    override fun onCreate() {
        super.onCreate()
        telecomServiceBridge.attach(this)
    }

    override fun onDestroy() {
        telecomServiceBridge.detach(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)

        callController.setCall(call)
        callSessionManager.onCallAdded(call)
        call.registerCallback(callCallback)

        refreshAudioRoutes()

        when (call.state) {
            Call.STATE_RINGING -> {
                callNotification.showIncoming()
            }

            Call.STATE_DIALING,
            Call.STATE_CONNECTING,
            Call.STATE_ACTIVE,
            Call.STATE_HOLDING -> {
                callNotification.cancelIncoming()
                callNotification.showOngoing()
                refreshAudioRoutes()
                launchOngoingScreenIfNeeded(call.state)
            }

            else -> {
                callNotification.showOngoing()
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)

        call.unregisterCallback(callCallback)

        callController.clearCall()
        callSessionManager.onCallRemoved()

        callNotification.cancelIncoming()
        callNotification.cancelOngoing()

        hasLaunchedOngoingScreen = false
    }

    @Deprecated("Deprecated by platform on API 34+, kept for pre-34 fallback")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)

        callSessionManager.updateAudioState(
            isMuted = audioState.isMuted,
            isSpeakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER
        )
        refreshAudioRoutes()
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        callSessionManager.updateAudioState(
            isMuted = isMuted,
            isSpeakerOn = callAudioController.getCurrentRoute()?.type == AudioRouteType.SPEAKER
        )
    }

    override fun onCallEndpointChanged(endpoint: CallEndpoint) {
        super.onCallEndpointChanged(endpoint)
        telecomServiceBridge.setCurrentCallEndpoint(endpoint)
        refreshAudioRoutes()
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        telecomServiceBridge.setAvailableCallEndpoints(availableEndpoints)
        refreshAudioRoutes()
    }

    private fun refreshAudioRoutes() {
        val current = callAudioController.getCurrentRoute()
        val available = callAudioController.getAvailableRoutes()
        callSessionManager.updateAvailableAudioRoutes(
            currentRoute = current,
            availableRoutes = available
        )
    }

    private fun launchOngoingScreenIfNeeded(state: Int) {
        if (state != Call.STATE_DIALING &&
            state != Call.STATE_CONNECTING &&
            state != Call.STATE_ACTIVE &&
            state != Call.STATE_HOLDING
        ) {
            return
        }

        if (hasLaunchedOngoingScreen) return
        hasLaunchedOngoingScreen = true

        val intent = Intent(
            this@CallTrackerInCallService,
            OngoingCallActivity::class.java
        ).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }

        startActivity(intent)
    }

    private val callCallback = object : Call.Callback() {

        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)

            callSessionManager.onCallStateChanged(call, state)

            when (state) {
                Call.STATE_RINGING -> {
                    hasLaunchedOngoingScreen = false
                    callNotification.showIncoming()
                }

                Call.STATE_DIALING,
                Call.STATE_CONNECTING -> {
                    callNotification.cancelIncoming()
                    callNotification.showOngoing()
                    refreshAudioRoutes()
                    launchOngoingScreenIfNeeded(state)
                }

                Call.STATE_ACTIVE -> {
                    callNotification.cancelIncoming()
                    callNotification.showOngoing()
                    refreshAudioRoutes()
                    launchOngoingScreenIfNeeded(state)
                }

                Call.STATE_HOLDING -> {
                    callNotification.cancelIncoming()
                    callNotification.showOngoing()
                    refreshAudioRoutes()
                    launchOngoingScreenIfNeeded(state)
                }

                Call.STATE_DISCONNECTED -> {
                    callNotification.cancelIncoming()
                    callNotification.cancelOngoing()
                    hasLaunchedOngoingScreen = false
                }
            }
        }
    }
}