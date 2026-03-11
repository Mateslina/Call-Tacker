package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioController
import cz.cvut.fit.calltracker.features.telecom.audio.CallAudioControllerImpl
import cz.cvut.fit.calltracker.features.telecom.contacts.CallerInfoResolver
import cz.cvut.fit.calltracker.features.telecom.contacts.CallerInfoResolverImpl
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManager
import cz.cvut.fit.calltracker.features.telecom.session.CallSessionManagerImpl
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