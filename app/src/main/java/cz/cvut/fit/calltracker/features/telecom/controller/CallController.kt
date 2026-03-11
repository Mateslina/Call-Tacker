package cz.cvut.fit.calltracker.features.telecom.controller

import android.telecom.Call
import android.telecom.VideoProfile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallController @Inject constructor() {

    @Volatile
    private var currentCall: Call? = null

    fun setCall(call: Call?) {
        currentCall = call
    }

    fun clearCall() {
        currentCall = null
    }

    fun hasCall(): Boolean = currentCall != null

    fun answer() {
        currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun decline() {
        currentCall?.reject(false, null)
    }

    fun disconnect() {
        currentCall?.disconnect()
    }

    fun playDtmfTone(digit: Char) {
        currentCall?.playDtmfTone(digit)
    }

    fun stopDtmfTone() {
        currentCall?.stopDtmfTone()
    }

    fun hold() {
        currentCall?.hold()
    }

    fun unhold() {
        currentCall?.unhold()
    }

    fun canHold(): Boolean {
        val details = currentCall?.details ?: return false
        return details.can(Call.Details.CAPABILITY_HOLD)
    }

    fun swapConference() {
        currentCall?.swapConference()
    }

    fun mergeConference() {
        currentCall?.mergeConference()
    }
}