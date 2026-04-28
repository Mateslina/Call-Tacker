package cz.jagu.calltracker.core.di

import cz.jagu.calltracker.core.background.CallTrackingServiceController
import cz.jagu.calltracker.startup.CallMonitorStartup
import cz.jagu.calltracker.startup.TimeTrackingStartup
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