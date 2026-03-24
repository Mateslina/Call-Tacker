package cz.cvut.fit.calltracker

import android.app.Application
import cz.cvut.fit.calltracker.features.timetracking.CallTimeTrackingInitializer
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitorInitializer
import dagger.hilt.android.HiltAndroidApp
import jakarta.inject.Inject

@HiltAndroidApp
class CallTrackerApp : Application() {

    @Inject
    lateinit var callMonitorInitializer: CallMonitorInitializer

    @Inject
    lateinit var callTimeTrackingInitializer: CallTimeTrackingInitializer

    override fun onCreate() {
        super.onCreate()

        callMonitorInitializer.init()
        callTimeTrackingInitializer.init()
    }
}