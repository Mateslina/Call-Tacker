package cz.jagu.calltracker.features.timetracking.callmonitor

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

    /**
     * Last globally known number. This can be stale during in-call waiting.
     * Never use it as the nested accepted call number unless it was captured during
     * the current ringing window.
     */
    private var lastKnownPhoneNumber: String? = null
    private var lastKnownPhoneNumberCapturedAtMillis: Long? = null

    private var wasOffhookBeforeCurrentRinging = false
    private var currentRingingStartedAtMillis: Long? = null
    private var currentRingingPhoneNumber: String? = null
    private var currentRingingPhoneNumberCapturedAtMillis: Long? = null

    /**
     * Legacy listener:
     * - pre Android 12: handles state and number together
     * - Android 12+: kept as a best-effort phone-number hint source only
     */
    @Suppress("DEPRECATION")
    private val legacyListener = object : PhoneStateListener() {
        @Deprecated("Deprecated in Java")
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            val now = System.currentTimeMillis()
            val phoneNumberHint = phoneNumber?.takeIf { it.isNotBlank() }

            if (phoneNumberHint != null) {
                capturePhoneNumber(
                    phoneNumber = phoneNumberHint,
                    source = "PhoneStateListener",
                    capturedAtMillis = now
                )
            }

            if (!isUsingModernCallback) {
                handleTelephonyStateChanged(
                    newState = state,
                    source = "PhoneStateListener",
                    phoneNumberHint = phoneNumberHint,
                    now = now
                )
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private val modernCallback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
            handleTelephonyStateChanged(
                newState = state,
                source = "TelephonyCallback",
                phoneNumberHint = null,
                now = System.currentTimeMillis()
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
            clearKnownNumber()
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
        clearKnownNumber()
        clearCurrentRinging()

        _state.value = _state.value.copy(
            isMonitoring = false,
            telephonyState = null,
            isCallOngoing = false,
            isIncomingRinging = false,
            isIncomingRingingDuringActiveCall = false,
            lastIncomingRingingAtMillis = null,
            lastKnownPhoneNumber = null
        )
    }

    private fun capturePhoneNumber(
        phoneNumber: String,
        source: String,
        capturedAtMillis: Long
    ) {
        val cleaned = phoneNumber.takeIf { it.isNotBlank() } ?: return

        lastKnownPhoneNumber = cleaned
        lastKnownPhoneNumberCapturedAtMillis = capturedAtMillis

        if (_state.value.isIncomingRinging) {
            currentRingingPhoneNumber = cleaned
            currentRingingPhoneNumberCapturedAtMillis = capturedAtMillis
        }

        _state.value = _state.value.copy(
            lastKnownPhoneNumber = cleaned
        )

        Log.d(
            TAG,
            "$source captured number=$cleaned, " +
                    "isIncomingRinging=${_state.value.isIncomingRinging}, " +
                    "capturedAtMillis=$capturedAtMillis"
        )
    }

    private fun handleTelephonyStateChanged(
        newState: Int,
        source: String,
        phoneNumberHint: String?,
        now: Long
    ) {
        val previousState = lastKnownTelephonyState
        lastKnownTelephonyState = newState

        val wasCallActiveBeforeRinging = previousState == TelephonyManager.CALL_STATE_OFFHOOK
        val isRingingDuringActiveCall = newState == TelephonyManager.CALL_STATE_RINGING &&
                wasCallActiveBeforeRinging
        val isOngoingForState = newState == TelephonyManager.CALL_STATE_OFFHOOK || isRingingDuringActiveCall

        if (newState == TelephonyManager.CALL_STATE_RINGING) {
            wasOffhookBeforeCurrentRinging = wasCallActiveBeforeRinging
            currentRingingStartedAtMillis = now

            val freshHint = phoneNumberHint?.takeIf { it.isNotBlank() }
            if (freshHint != null) {
                currentRingingPhoneNumber = freshHint
                currentRingingPhoneNumberCapturedAtMillis = now
                lastKnownPhoneNumber = freshHint
                lastKnownPhoneNumberCapturedAtMillis = now
            } else if (!wasCallActiveBeforeRinging) {
                currentRingingPhoneNumber = freshLastKnownNumber(now)
                currentRingingPhoneNumberCapturedAtMillis = lastKnownPhoneNumberCapturedAtMillis
            } else {
                /*
                 * Critical multicall rule:
                 * In an already active call, the globally last-known number usually belongs
                 * to the foreground call. If the second incoming number is not freshly
                 * delivered during this ringing window, keep it unknown instead of using
                 * the first call's number. Otherwise the second accepted call inherits the
                 * first call's project/tags/integration mapping.
                 */
                currentRingingPhoneNumber = null
                currentRingingPhoneNumberCapturedAtMillis = null
            }
        }

        _state.value = _state.value.copy(
            telephonyState = newState,
            isCallOngoing = isOngoingForState,
            isIncomingRinging = newState == TelephonyManager.CALL_STATE_RINGING,
            isIncomingRingingDuringActiveCall = isRingingDuringActiveCall,
            lastIncomingRingingAtMillis = if (newState == TelephonyManager.CALL_STATE_RINGING) {
                now
            } else {
                _state.value.lastIncomingRingingAtMillis
            },
            lastKnownPhoneNumber = lastKnownPhoneNumber
        )

        Log.d(
            TAG,
            "$source state changed: previousState=$previousState, newState=$newState, " +
                    "lastKnownPhoneNumber=$lastKnownPhoneNumber, " +
                    "currentRingingPhoneNumber=$currentRingingPhoneNumber, " +
                    "wasOffhookBeforeCurrentRinging=$wasOffhookBeforeCurrentRinging"
        )

        if (newState == TelephonyManager.CALL_STATE_RINGING) {
            _events.tryEmit(
                CallMonitorEvent.IncomingRinging(
                    ringingAtMillis = now,
                    number = currentRingingPhoneNumber,
                    wasAlreadyInCall = wasCallActiveBeforeRinging
                )
            )
        }

        val started = previousState != TelephonyManager.CALL_STATE_OFFHOOK &&
                newState == TelephonyManager.CALL_STATE_OFFHOOK

        val ended = previousState == TelephonyManager.CALL_STATE_OFFHOOK &&
                newState == TelephonyManager.CALL_STATE_IDLE

        if (started) {
            val wasIncomingAcceptedDuringActiveCall = previousState == TelephonyManager.CALL_STATE_RINGING &&
                    wasOffhookBeforeCurrentRinging

            val startedNumber = if (wasIncomingAcceptedDuringActiveCall) {
                currentRingingPhoneNumber
            } else {
                currentRingingPhoneNumber ?: lastKnownPhoneNumber
            }

            _state.value = _state.value.copy(
                lastCallStartedAtMillis = now,
                isCallOngoing = true,
                isIncomingRinging = false,
                isIncomingRingingDuringActiveCall = false,
                lastKnownPhoneNumber = startedNumber
            )

            Log.d(
                TAG,
                "Emitting CallStarted event at $now with number=$startedNumber, " +
                        "wasIncomingAcceptedDuringActiveCall=$wasIncomingAcceptedDuringActiveCall"
            )

            _events.tryEmit(
                CallMonitorEvent.CallStarted(
                    startedAtMillis = now,
                    number = startedNumber,
                    wasIncomingAcceptedDuringActiveCall = wasIncomingAcceptedDuringActiveCall
                )
            )

            clearCurrentRinging()
        }

        if (ended) {
            _state.value = _state.value.copy(
                lastCallEndedAtMillis = now,
                isCallOngoing = false,
                isIncomingRinging = false,
                isIncomingRingingDuringActiveCall = false,
                lastIncomingRingingAtMillis = null,
                lastKnownPhoneNumber = lastKnownPhoneNumber
            )

            Log.d(TAG, "Emitting CallEnded event at $now")

            _events.tryEmit(
                CallMonitorEvent.CallEnded(
                    endedAtMillis = now,
                    expectedActiveEntryId = null,
                    mayRestoreHeldCall = false
                )
            )

            clearKnownNumber()
            clearCurrentRinging()
            _state.value = _state.value.copy(
                lastKnownPhoneNumber = null
            )
        }

        if (newState == TelephonyManager.CALL_STATE_IDLE && previousState == TelephonyManager.CALL_STATE_RINGING) {
            clearCurrentRinging()
            _state.value = _state.value.copy(
                isIncomingRinging = false,
                isIncomingRingingDuringActiveCall = false,
                lastIncomingRingingAtMillis = null
            )
        }
    }

    private fun freshLastKnownNumber(now: Long): String? {
        val capturedAt = lastKnownPhoneNumberCapturedAtMillis ?: return null
        if (now - capturedAt > FRESH_NUMBER_HINT_WINDOW_MS) return null
        return lastKnownPhoneNumber
    }

    private fun clearKnownNumber() {
        lastKnownPhoneNumber = null
        lastKnownPhoneNumberCapturedAtMillis = null
    }

    private fun clearCurrentRinging() {
        wasOffhookBeforeCurrentRinging = false
        currentRingingStartedAtMillis = null
        currentRingingPhoneNumber = null
        currentRingingPhoneNumberCapturedAtMillis = null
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
        private const val FRESH_NUMBER_HINT_WINDOW_MS = 3_000L
    }
}
