package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.background.CallTrackingServiceController
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackgroundTrackingEntryPoint {
    fun callTrackingServiceController(): CallTrackingServiceController
}
