package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.features.recents.data.CallLogRepositoryImpl
import cz.cvut.fit.calltracker.features.recents.domain.CallLogRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RecentsModule {
    @Binds
    @Singleton
    abstract fun bindCallLogRepository(
        impl: CallLogRepositoryImpl
    ): CallLogRepository
}