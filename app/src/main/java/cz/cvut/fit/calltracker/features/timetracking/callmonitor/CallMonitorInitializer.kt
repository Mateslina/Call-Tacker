package cz.cvut.fit.calltracker.features.timetracking.callmonitor

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallMonitorInitializer @Inject constructor(
    private val callMonitor: CallMonitor
) {

    fun init() {
        callMonitor.start()
    }
}