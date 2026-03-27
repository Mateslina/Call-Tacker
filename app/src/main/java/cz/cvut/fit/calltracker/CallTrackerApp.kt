package cz.cvut.fit.calltracker

import android.app.Application
import cz.cvut.fit.calltracker.startup.CallMonitorStartup
import cz.cvut.fit.calltracker.startup.TimeTrackingStartup
import dagger.hilt.android.HiltAndroidApp
import jakarta.inject.Inject

@HiltAndroidApp
class CallTrackerApp : Application() {

    @Inject
    lateinit var callMonitorStartup: CallMonitorStartup

    @Inject
    lateinit var timeTrackingStartup: TimeTrackingStartup

    override fun onCreate() {
        super.onCreate()

        callMonitorStartup.init()
        timeTrackingStartup.init()
    }
}