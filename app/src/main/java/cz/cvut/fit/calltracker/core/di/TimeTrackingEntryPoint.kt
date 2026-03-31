package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.background.CallTrackingServiceController
import cz.cvut.fit.calltracker.startup.CallMonitorStartup
import cz.cvut.fit.calltracker.startup.TimeTrackingStartup
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TimeTrackingEntryPoint {
    fun callMonitorStartup(): CallMonitorStartup
    fun timeTrackingStartup(): TimeTrackingStartup
    fun callTrackingServiceController(): CallTrackingServiceController
}