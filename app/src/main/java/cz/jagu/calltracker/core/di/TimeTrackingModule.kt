package cz.jagu.calltracker.core.di

import cz.jagu.calltracker.features.timetracking.calllog.CallLogResolver
import cz.jagu.calltracker.features.timetracking.calllog.CallLogResolverImpl
import cz.jagu.calltracker.features.timetracking.callmonitor.CallMonitor
import cz.jagu.calltracker.features.timetracking.callmonitor.TelephonyCallMonitor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeTrackingModule {

    @Binds
    @Singleton
    abstract fun bindCallMonitor(
        impl: TelephonyCallMonitor
    ): CallMonitor

    @Binds
    @Singleton
    abstract fun bindCallLogResolver(
        impl: CallLogResolverImpl
    ): CallLogResolver
}