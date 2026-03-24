package cz.cvut.fit.calltracker.features.timetracking.callmonitor

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharedFlow

interface CallMonitor {
    val state: StateFlow<CallMonitorState>
    val events: SharedFlow<CallMonitorEvent>

    fun start()
    fun stop()
}