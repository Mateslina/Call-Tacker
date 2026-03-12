package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.core.calling.data.AndroidCallPlacerRepository
import cz.cvut.fit.calltracker.core.calling.domain.CallPlacerRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CallingModule {

    @Binds
    @Singleton
    abstract fun bindCallPlacerRepository(
        impl: AndroidCallPlacerRepository
    ): CallPlacerRepository
}