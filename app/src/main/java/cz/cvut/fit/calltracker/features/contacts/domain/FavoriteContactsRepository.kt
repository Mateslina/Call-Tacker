package cz.cvut.fit.calltracker.features.contacts.domain

import kotlinx.coroutines.flow.Flow

interface FavoriteContactsRepository {
    fun observeFavoriteLookupKeys(): Flow<Set<String>>
    suspend fun toggleFavorite(lookupKey: String)
}