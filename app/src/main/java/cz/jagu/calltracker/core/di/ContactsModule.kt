package cz.jagu.calltracker.core.di

import cz.jagu.calltracker.features.contacts.data.AndroidContactsRepository
import cz.jagu.calltracker.features.contacts.domain.ContactsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ContactsModule {

    @Binds
    @Singleton
    abstract fun bindContactsRepository(
        impl: AndroidContactsRepository
    ): ContactsRepository
}