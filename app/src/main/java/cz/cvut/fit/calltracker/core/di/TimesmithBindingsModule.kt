package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.timesmith.auth.TimesmithAccessTokenProvider
import cz.cvut.fit.calltracker.core.timesmith.auth.TimesmithAccessTokenStore
import cz.cvut.fit.calltracker.core.timesmith.data.TimesmithRepositoryImpl
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import cz.cvut.fit.calltracker.features.timetracking.export.data.CallExportRepositoryImpl
import cz.cvut.fit.calltracker.features.timetracking.export.domain.CallExportRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TimesmithBindingsModule {

    @Binds
    @Singleton
    abstract fun bindTimesmithRepository(
        impl: TimesmithRepositoryImpl
    ): TimesmithRepository

    @Binds
    @Singleton
    abstract fun bindTimesmithAccessTokenProvider(
        impl: TimesmithAccessTokenStore
    ): TimesmithAccessTokenProvider

    @Binds
    @Singleton
    abstract fun bindCallExportRepository(
        impl: CallExportRepositoryImpl
    ): CallExportRepository
}