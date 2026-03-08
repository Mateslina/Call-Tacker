package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManagerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TelecomModule {

    @Binds
    @Singleton
    abstract fun bindCallSessionManager(
        impl: CallSessionManagerImpl
    ): CallSessionManager
}