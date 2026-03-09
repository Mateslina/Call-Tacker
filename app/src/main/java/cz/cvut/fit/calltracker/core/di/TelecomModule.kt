package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.core.telecom.audio.CallAudioControllerImpl
import cz.cvut.fit.calltracker.core.telecom.contacts.CallerInfoResolver
import cz.cvut.fit.calltracker.core.telecom.contacts.CallerInfoResolverImpl
import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.core.telecom.session.CallSessionManagerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class TelecomBindingsModule {

    @Binds
    abstract fun bindCallerInfoResolver(
        impl: CallerInfoResolverImpl
    ): CallerInfoResolver

    @Binds
    abstract fun bindCallAudioController(
        impl: CallAudioControllerImpl
    ): CallAudioController

    @Binds
    abstract fun bindCallSessionManager(
        impl: CallSessionManagerImpl
    ): CallSessionManager
}