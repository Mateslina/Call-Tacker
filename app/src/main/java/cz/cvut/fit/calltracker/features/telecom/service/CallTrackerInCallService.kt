package cz.cvut.fit.calltracker.features.telecom.service

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import cz.cvut.fit.calltracker.features.telecom.audio.AudioRouteType
import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.features.telecom.audio.TelecomServiceBridge
import cz.cvut.fit.calltracker.features.telecom.notification.CallNotification
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallStatus
import cz.cvut.fit.calltracker.features.telecom.ui.CallScreenPresentationDecider
import cz.cvut.fit.calltracker.features.telecom.ui.IncomingCallActivity
import cz.cvut.fit.calltracker.features.telecom.ui.OngoingCallActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallTrackerInCallService : InCallService() {

    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification
    @Inject lateinit var telecomServiceBridge: TelecomServiceBridge
    @Inject lateinit var callAudioController: CallAudioController

    private var hasLaunchedOngoingScreen = false
    private var hasLaunchedIncomingScreen = false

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

        callSessionManager.onCallAdded(call)
        call.registerCallback(callCallback)

        refreshAudioRoutes()
        updateUiForSession()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)

        call.unregisterCallback(callCallback)
        callSessionManager.onCallRemoved(call)

        refreshAudioRoutes()
        updateUiForSession()
    }

    @Deprecated("Deprecated by platform")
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

    private fun updateUiForSession() {
        val state = callSessionManager.state.value

        when {
            state.incomingCall != null -> {
                showIncomingUi()
            }

            state.primaryCall != null && state.status != CallStatus.Disconnected -> {
                showOngoingUi()
            }

            else -> {
                clearUi()
            }
        }
    }

    private fun showIncomingUi() {
        val ongoingVisible = OngoingCallActivity.isVisibleInForeground()

        if (ongoingVisible) {
            hasLaunchedIncomingScreen = false
            hasLaunchedOngoingScreen = true
            callNotification.showIncoming(CallNotification.IncomingStyle.HEADS_UP)
            return
        }

        callNotification.cancelOngoing()

        val shouldShowFullScreen =
            CallScreenPresentationDecider.shouldShowIncomingFullScreen(this)

        if (shouldShowFullScreen) {
            callNotification.showIncoming(CallNotification.IncomingStyle.SILENT)

            if (!hasLaunchedIncomingScreen) {
                hasLaunchedIncomingScreen = true
                hasLaunchedOngoingScreen = false

                val intent = Intent(
                    this,
                    IncomingCallActivity::class.java
                ).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                }

                startActivity(intent)
            }
        } else {
            hasLaunchedIncomingScreen = false
            hasLaunchedOngoingScreen = false
            callNotification.showIncoming(CallNotification.IncomingStyle.HEADS_UP)
        }
    }

    private fun showOngoingUi() {
        callNotification.cancelIncoming()
        callNotification.showOngoing()

        if (OngoingCallActivity.isVisibleInForeground()) {
            hasLaunchedOngoingScreen = true
            hasLaunchedIncomingScreen = false
            return
        }

        if (hasLaunchedOngoingScreen) return

        hasLaunchedOngoingScreen = true
        hasLaunchedIncomingScreen = false

        val intent = Intent(
            this,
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

    private fun clearUi() {
        callNotification.cancelIncoming()
        callNotification.cancelOngoing()

        hasLaunchedIncomingScreen = false
        hasLaunchedOngoingScreen = false
    }

    private val callCallback = object : Call.Callback() {

        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)

            callSessionManager.onCallStateChanged(call, state)

            refreshAudioRoutes()
            updateUiForSession()
        }
    }
}