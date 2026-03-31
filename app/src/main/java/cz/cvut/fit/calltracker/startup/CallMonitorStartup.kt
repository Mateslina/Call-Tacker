package cz.cvut.fit.calltracker.startup

import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitor
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallMonitorStartup @Inject constructor(
    private val callMonitor: CallMonitor
) {

    fun startMonitoring() {
        callMonitor.start()
    }
}