package cz.cvut.fit.calltracker.features.telecom.model

import android.telecom.Call
import android.os.SystemClock

data class TrackedCall(
    val id: String,
    val call: Call,
    val createdAt: Long = SystemClock.elapsedRealtime()
)