package cz.cvut.fit.calltracker.features.timetracking.callmonitor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class TelephonyCallMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) : CallMonitor {

    private val telephonyManager =
        context.getSystemService(TelephonyManager::class.java)

    private val _state = MutableStateFlow(CallMonitorState())
    override val state: StateFlow<CallMonitorState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<CallMonitorEvent>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val events: SharedFlow<CallMonitorEvent> = _events.asSharedFlow()

    private var isStarted = false
    private var lastKnownTelephonyState: Int? = null
    private var lastKnownPhoneNumber: String? = null

    private val callback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ModernTelephonyCallback { state ->
                handleTelephonyStateChanged(state)
            }
        } else {
            null
        }

    @Suppress("DEPRECATION")
    private val legacyListener = object : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            val normalizedIncoming = phoneNumber?.takeIf { it.isNotBlank() }
            if (!normalizedIncoming.isNullOrBlank()) {
                lastKnownPhoneNumber = normalizedIncoming
            }
            handleTelephonyStateChanged(state)
        }
    }

    override fun start() {
        if (isStarted) {
            Log.d(TAG, "start ignored: already started")
            return
        }

        if (!hasReadPhoneStatePermission()) {
            Log.d(TAG, "start ignored: READ_PHONE_STATE permission missing")
            return
        }

        if (telephonyManager == null) {
            Log.w(TAG, "start ignored: telephonyManager is null")
            return
        }

        isStarted = true

        _state.value = _state.value.copy(
            isMonitoring = true
        )

        Log.d(TAG, "Starting telephony call monitor")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val registeredCallback = callback ?: run {
                Log.w(TAG, "start aborted: callback is null")
                isStarted = false
                _state.value = _state.value.copy(isMonitoring = false)
                return
            }

            telephonyManager.registerTelephonyCallback(
                context.mainExecutor,
                registeredCallback
            )
        } else {
            @Suppress("DEPRECATION")
            telephonyManager.listen(
                legacyListener,
                PhoneStateListener.LISTEN_CALL_STATE
            )
        }

        val initialState = telephonyManager.callState
        lastKnownTelephonyState = initialState
        if (initialState == TelephonyManager.CALL_STATE_IDLE) {
            lastKnownPhoneNumber = null
        }

        _state.value = _state.value.copy(
            telephonyState = initialState,
            isCallOngoing = initialState == TelephonyManager.CALL_STATE_OFFHOOK
        )

        Log.d(TAG, "Telephony call monitor started, initialState=$initialState")
    }

    override fun stop() {
        if (!isStarted) {
            Log.d(TAG, "stop ignored: not started")
            return
        }

        val manager = telephonyManager
        if (manager == null) {
            Log.w(TAG, "stop ignored: telephonyManager is null")
            isStarted = false
            lastKnownTelephonyState = null
            lastKnownPhoneNumber = null
            _state.value = _state.value.copy(
                isMonitoring = false,
                telephonyState = null,
                isCallOngoing = false
            )
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            callback?.let(manager::unregisterTelephonyCallback)
        } else {
            @Suppress("DEPRECATION")
            manager.listen(
                legacyListener,
                PhoneStateListener.LISTEN_NONE
            )
        }

        isStarted = false
        lastKnownTelephonyState = null
        lastKnownPhoneNumber = null

        _state.value = _state.value.copy(
            isMonitoring = false,
            telephonyState = null,
            isCallOngoing = false
        )

        Log.d(TAG, "Telephony call monitor stopped")
    }

    private fun handleTelephonyStateChanged(newState: Int) {
        val previousState = lastKnownTelephonyState
        lastKnownTelephonyState = newState

        val now = System.currentTimeMillis()

        _state.value = _state.value.copy(
            telephonyState = newState,
            isCallOngoing = newState == TelephonyManager.CALL_STATE_OFFHOOK
        )

        Log.d(
            TAG,
            "Telephony state changed: previousState=$previousState, newState=$newState, lastKnownPhoneNumber=$lastKnownPhoneNumber"
        )

        val started =
            previousState != TelephonyManager.CALL_STATE_OFFHOOK &&
                    newState == TelephonyManager.CALL_STATE_OFFHOOK

        val ended =
            previousState == TelephonyManager.CALL_STATE_OFFHOOK &&
                    newState == TelephonyManager.CALL_STATE_IDLE

        if (started) {
            _state.value = _state.value.copy(
                lastCallStartedAtMillis = now,
                isCallOngoing = true
            )

            Log.d(TAG, "Emitting CallStarted event at $now with number=$lastKnownPhoneNumber")

            _events.tryEmit(
                CallMonitorEvent.CallStarted(
                    startedAtMillis = now,
                    number = lastKnownPhoneNumber
                )
            )
        }

        if (ended) {
            _state.value = _state.value.copy(
                lastCallEndedAtMillis = now,
                isCallOngoing = false
            )

            Log.d(TAG, "Emitting CallEnded event at $now")

            _events.tryEmit(
                CallMonitorEvent.CallEnded(
                    endedAtMillis = now
                )
            )

            lastKnownPhoneNumber = null
        }
    }

    private fun hasReadPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private class ModernTelephonyCallback(
        private val onStateChanged: (Int) -> Unit
    ) : TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
            onStateChanged(state)
        }
    }

    private companion object {
        private const val TAG = "TelephonyCallMonitor"
    }
}