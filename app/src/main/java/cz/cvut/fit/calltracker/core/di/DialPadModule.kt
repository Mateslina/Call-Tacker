package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.features.dialpad.data.AndroidCallPlacerRepository
import cz.cvut.fit.calltracker.features.dialpad.domain.CallPlacerRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DialPadModule {

    @Binds
    @Singleton
    abstract fun bindCallPlacerRepository(
        impl: AndroidCallPlacerRepository
    ): CallPlacerRepository
}