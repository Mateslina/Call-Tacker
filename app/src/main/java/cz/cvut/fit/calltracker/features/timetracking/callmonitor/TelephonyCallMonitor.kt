package cz.cvut.fit.calltracker.features.timetracking.callmonitor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.RequiresApi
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
    private var isUsingModernCallback = false
    private var lastKnownTelephonyState: Int? = null
    private var lastKnownPhoneNumber: String? = null

    /**
     * Legacy listener:
     * - on pre-Android 12 handles both state and number
     * - on Android 12+ is kept only as a best-effort source of phone-number hints
     */
    @Suppress("DEPRECATION")
    private val legacyListener = object : PhoneStateListener() {
        @Deprecated("Deprecated in Java")
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            capturePhoneNumber(
                phoneNumber = phoneNumber,
                source = "PhoneStateListener"
            )

            if (!isUsingModernCallback) {
                handleTelephonyStateChanged(
                    newState = state,
                    source = "PhoneStateListener"
                )
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private val modernCallback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
            handleTelephonyStateChanged(
                newState = state,
                source = "TelephonyCallback"
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    override fun start() {
        if (isStarted) {
            Log.d(TAG, "start ignored: already started")
            return
        }

        if (!hasReadPhoneStatePermission()) {
            Log.d(TAG, "start ignored: READ_PHONE_STATE permission missing")
            return
        }

        val manager = telephonyManager
        if (manager == null) {
            Log.w(TAG, "start ignored: telephonyManager is null")
            return
        }

        isStarted = true
        isUsingModernCallback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        _state.value = _state.value.copy(
            isMonitoring = true
        )

        Log.d(
            TAG,
            "Starting telephony call monitor, api=${Build.VERSION.SDK_INT}, " +
                    "usingModernCallback=$isUsingModernCallback, hasReadCallLog=${hasReadCallLogPermission()}"
        )

        if (isUsingModernCallback) {
            registerModernCallback(manager)
            registerLegacyNumberHints(manager)
        } else {
            registerLegacyStateListener(manager)
        }

        syncInitialState(manager)
    }

    override fun stop() {
        if (!isStarted) {
            Log.d(TAG, "stop ignored: not started")
            return
        }

        val manager = telephonyManager
        if (manager == null) {
            Log.w(TAG, "stop ignored: telephonyManager is null")
            resetStoppedState()
            return
        }

        if (isUsingModernCallback && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                manager.unregisterTelephonyCallback(modernCallback)
            }.onFailure { throwable ->
                Log.w(TAG, "Failed to unregister TelephonyCallback", throwable)
            }

            unregisterLegacyListener(manager)
        } else {
            unregisterLegacyListener(manager)
        }

        resetStoppedState()

        Log.d(TAG, "Telephony call monitor stopped")
    }

    private fun registerLegacyStateListener(manager: TelephonyManager) {
        @Suppress("DEPRECATION")
        manager.listen(
            legacyListener,
            PhoneStateListener.LISTEN_CALL_STATE
        )
    }

    private fun registerLegacyNumberHints(manager: TelephonyManager) {
        @Suppress("DEPRECATION")
        manager.listen(
            legacyListener,
            PhoneStateListener.LISTEN_CALL_STATE
        )
    }

    private fun unregisterLegacyListener(manager: TelephonyManager) {
        @Suppress("DEPRECATION")
        manager.listen(
            legacyListener,
            PhoneStateListener.LISTEN_NONE
        )
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerModernCallback(manager: TelephonyManager) {
        manager.registerTelephonyCallback(
            context.mainExecutor,
            modernCallback
        )
    }

    private fun syncInitialState(manager: TelephonyManager) {
        val initialState = manager.callState
        lastKnownTelephonyState = initialState

        if (initialState == TelephonyManager.CALL_STATE_IDLE) {
            lastKnownPhoneNumber = null
        }

        _state.value = _state.value.copy(
            telephonyState = initialState,
            isCallOngoing = initialState == TelephonyManager.CALL_STATE_OFFHOOK,
            lastKnownPhoneNumber = lastKnownPhoneNumber
        )

        Log.d(
            TAG,
            "Telephony call monitor started, initialState=$initialState, " +
                    "lastKnownPhoneNumber=$lastKnownPhoneNumber"
        )
    }

    private fun resetStoppedState() {
        isStarted = false
        isUsingModernCallback = false
        lastKnownTelephonyState = null
        lastKnownPhoneNumber = null

        _state.value = _state.value.copy(
            isMonitoring = false,
            telephonyState = null,
            isCallOngoing = false,
            lastKnownPhoneNumber = null
        )
    }

    private fun capturePhoneNumber(
        phoneNumber: String?,
        source: String
    ) {
        val normalized = phoneNumber?.takeIf { it.isNotBlank() } ?: return

        if (normalized == lastKnownPhoneNumber) return

        lastKnownPhoneNumber = normalized
        _state.value = _state.value.copy(
            lastKnownPhoneNumber = normalized
        )

        Log.d(TAG, "$source captured number=$normalized")
    }

    private fun handleTelephonyStateChanged(
        newState: Int,
        source: String
    ) {
        val previousState = lastKnownTelephonyState
        lastKnownTelephonyState = newState

        val now = System.currentTimeMillis()

        _state.value = _state.value.copy(
            telephonyState = newState,
            isCallOngoing = newState == TelephonyManager.CALL_STATE_OFFHOOK,
            lastKnownPhoneNumber = lastKnownPhoneNumber
        )

        Log.d(
            TAG,
            "$source state changed: previousState=$previousState, newState=$newState, " +
                    "lastKnownPhoneNumber=$lastKnownPhoneNumber"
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
                isCallOngoing = true,
                lastKnownPhoneNumber = lastKnownPhoneNumber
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
                isCallOngoing = false,
                lastKnownPhoneNumber = lastKnownPhoneNumber
            )

            Log.d(TAG, "Emitting CallEnded event at $now")

            _events.tryEmit(
                CallMonitorEvent.CallEnded(
                    endedAtMillis = now
                )
            )

            lastKnownPhoneNumber = null
            _state.value = _state.value.copy(
                lastKnownPhoneNumber = null
            )
        }
    }

    private fun hasReadPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasReadCallLogPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        private const val TAG = "TelephonyCallMonitor"
    }
}