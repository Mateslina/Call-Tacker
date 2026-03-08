package cz.cvut.fit.calltracker.core.telecom.controller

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

    fun hasCall(): Boolean {
        return currentCall != null
    }

    fun answer() {
        currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun decline() {
        currentCall?.reject(false, null)
    }

    fun disconnect() {
        currentCall?.disconnect()
    }
}