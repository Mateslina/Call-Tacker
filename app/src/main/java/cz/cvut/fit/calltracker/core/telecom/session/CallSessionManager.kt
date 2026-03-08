package cz.cvut.fit.calltracker.core.telecom.session

import android.telecom.Call
import kotlinx.coroutines.flow.StateFlow

/**
 * Central manager responsible for maintaining the current call session state.
 *
 * This is the single source of truth for:
 * - UI
 * - notifications
 * - other app components reacting to call changes
 */
interface CallSessionManager {

    /** Stream of the current call state */
    val state: StateFlow<CallUiState>

    /** Called when Telecom reports a new call */
    fun onCallAdded(call: Call)

    /** Called whenever Telecom reports a state change */
    fun onCallStateChanged(call: Call, telecomState: Int)

    /** Called when the call is removed */
    fun onCallRemoved()
}