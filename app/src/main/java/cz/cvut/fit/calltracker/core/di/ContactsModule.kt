package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.features.contacts.data.AndroidContactsRepository
import cz.cvut.fit.calltracker.features.contacts.data.SharedPrefsFavoriteContactsRepository
import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import cz.cvut.fit.calltracker.features.contacts.domain.FavoriteContactsRepository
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

    @Binds
    @Singleton
    abstract fun bindFavoriteContactsRepository(
        impl: SharedPrefsFavoriteContactsRepository
    ): FavoriteContactsRepository
}