package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.features.timetracking.CallTimeTrackingInitializer
import cz.cvut.fit.calltracker.features.timetracking.callmonitor.CallMonitorInitializer
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TimeTrackingEntryPoint {
    fun callMonitorInitializer(): CallMonitorInitializer
    fun callTimeTrackingInitializer(): CallTimeTrackingInitializer
}