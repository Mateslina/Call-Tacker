package cz.cvut.fit.calltracker.features.telecom.controller

import android.telecom.Call
import android.telecom.VideoProfile
import cz.cvut.fit.calltracker.features.telecom.audio.TelecomServiceBridge
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.TelecomCallStore
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallController @Inject constructor(
    private val telecomCallStore: TelecomCallStore,
    private val callSessionManager: CallSessionManager,
    private val telecomServiceBridge: TelecomServiceBridge
) {

    fun hasCall(): Boolean = telecomCallStore.hasAnyCall()

    fun answer() {
        targetIncomingCall()?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun answer(callId: String) {
        telecomCallStore.getCall(callId)?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun decline() {
        targetIncomingCall()?.reject(false, null)
    }

    fun decline(callId: String) {
        telecomCallStore.getCall(callId)?.reject(false, null)
    }

    fun disconnect() {
        targetSelectedOrPrimaryCall()?.disconnect()
    }

    fun disconnect(callId: String) {
        telecomCallStore.getCall(callId)?.disconnect()
    }

    fun playDtmfTone(digit: Char) {
        targetSelectedOrPrimaryCall()?.playDtmfTone(digit)
    }

    fun playDtmfTone(callId: String, digit: Char) {
        telecomCallStore.getCall(callId)?.playDtmfTone(digit)
    }

    fun stopDtmfTone() {
        targetSelectedOrPrimaryCall()?.stopDtmfTone()
    }

    fun stopDtmfTone(callId: String) {
        telecomCallStore.getCall(callId)?.stopDtmfTone()
    }

    fun hold() {
        targetSelectedOrPrimaryCall()?.hold()
    }

    fun hold(callId: String) {
        telecomCallStore.getCall(callId)?.hold()
    }

    fun unhold() {
        targetSelectedOrPrimaryCall()?.unhold()
    }

    fun unhold(callId: String) {
        telecomCallStore.getCall(callId)?.unhold()
    }

    fun canHold(): Boolean {
        val details = targetSelectedOrPrimaryCall()?.details ?: return false
        return details.can(Call.Details.CAPABILITY_HOLD)
    }

    fun swapConference() {
        targetSelectedOrPrimaryCall()?.swapConference()
    }

    fun swapConference(callId: String) {
        telecomCallStore.getCall(callId)?.swapConference()
    }

    fun mergeConference() {
        targetSelectedOrPrimaryCall()?.mergeConference()
    }

    fun mergeConference(callId: String) {
        telecomCallStore.getCall(callId)?.mergeConference()
    }

    fun silenceRinger() {
        val service = telecomServiceBridge.currentService() ?: return

        runCatching {
            val method = service.javaClass.getMethod("silenceRinger")
            method.invoke(service)
        }
    }

    private fun targetIncomingCall(): Call? {
        val incomingId = callSessionManager.state.value.incomingCallId ?: return null
        return telecomCallStore.getCall(incomingId)
    }

    private fun targetSelectedOrPrimaryCall(): Call? {
        val sessionState = callSessionManager.state.value
        val preferredId = sessionState.selectedCallId ?: sessionState.primaryCallId ?: return null
        return telecomCallStore.getCall(preferredId)
    }
}