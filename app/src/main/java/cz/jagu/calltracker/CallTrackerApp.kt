package cz.jagu.calltracker

import android.app.Application
import cz.jagu.calltracker.startup.TimeTrackingStartup
import dagger.hilt.android.HiltAndroidApp
import jakarta.inject.Inject

@HiltAndroidApp
class CallTrackerApp : Application() {

    @Inject
    lateinit var timeTrackingStartup: TimeTrackingStartup

    override fun onCreate() {
        super.onCreate()

        timeTrackingStartup.init()
    }
}