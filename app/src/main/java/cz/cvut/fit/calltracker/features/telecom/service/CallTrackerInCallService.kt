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
import cz.cvut.fit.calltracker.features.telecom.notification.IncomingCallRinger
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallStatus
import cz.cvut.fit.calltracker.features.telecom.ui.CallScreenPresentationDecider
import cz.cvut.fit.calltracker.features.telecom.ui.IncomingCallActivity
import cz.cvut.fit.calltracker.features.telecom.ui.OngoingCallActivity
import cz.cvut.fit.calltracker.features.telecom.ui.PostCallActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallTrackerInCallService : InCallService() {

    @Inject lateinit var callSessionManager: CallSessionManager
    @Inject lateinit var callNotification: CallNotification
    @Inject lateinit var telecomServiceBridge: TelecomServiceBridge
    @Inject lateinit var callAudioController: CallAudioController
    @Inject lateinit var incomingCallRinger: IncomingCallRinger

    private var hasLaunchedOngoingScreen = false
    private var hasLaunchedIncomingScreen = false
    private var hasLaunchedPostCallScreen = false

    override fun onCreate() {
        super.onCreate()
        telecomServiceBridge.attach(this)
    }

    override fun onDestroy() {
        incomingCallRinger.stop()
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
        updateUiForSession()
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)

        callSessionManager.updateAudioState(
            isMuted = isMuted,
            isSpeakerOn = callAudioController.getCurrentRoute()?.type == AudioRouteType.SPEAKER
        )

        updateUiForSession()
    }

    override fun onCallEndpointChanged(endpoint: CallEndpoint) {
        super.onCallEndpointChanged(endpoint)

        telecomServiceBridge.setCurrentCallEndpoint(endpoint)
        refreshAudioRoutes()
        updateUiForSession()
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)

        telecomServiceBridge.setAvailableCallEndpoints(availableEndpoints)
        refreshAudioRoutes()
        updateUiForSession()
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

            state.lastEndedCall != null -> {
                showPostCallUi()
            }

            else -> {
                clearUi()
            }
        }
    }

    private fun showIncomingUi() {
        incomingCallRinger.start()

        val ongoingVisible = OngoingCallActivity.isVisibleInForeground()
        val incomingVisible = IncomingCallActivity.isVisibleInForeground()

        hasLaunchedPostCallScreen = false

        if (ongoingVisible || incomingVisible) {
            hasLaunchedIncomingScreen = incomingVisible
            hasLaunchedOngoingScreen = ongoingVisible
            callNotification.showIncoming(CallNotification.IncomingStyle.SILENT)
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
        incomingCallRinger.stop()
        callNotification.cancelIncoming()

        hasLaunchedPostCallScreen = false

        // Ongoing notification should never pop up as heads-up.
        // It should only appear silently in the notification shade / top bar.
        callNotification.showOngoing(CallNotification.OngoingStyle.SILENT)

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

    private fun showPostCallUi() {
        incomingCallRinger.stop()
        callNotification.cancelIncoming()
        callNotification.cancelOngoing()

        hasLaunchedIncomingScreen = false
        hasLaunchedOngoingScreen = false

        if (PostCallActivity.isVisibleInForeground()) {
            hasLaunchedPostCallScreen = true
            return
        }

        if (hasLaunchedPostCallScreen) return

        hasLaunchedPostCallScreen = true
        PostCallActivity.start(this)
    }

    private fun clearUi() {
        incomingCallRinger.stop()
        callNotification.cancelIncoming()
        callNotification.cancelOngoing()

        hasLaunchedIncomingScreen = false
        hasLaunchedOngoingScreen = false
        hasLaunchedPostCallScreen = false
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