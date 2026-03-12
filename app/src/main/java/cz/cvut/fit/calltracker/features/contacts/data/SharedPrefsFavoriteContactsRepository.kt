package cz.cvut.fit.calltracker.features.contacts.data

import android.content.Context
import android.content.SharedPreferences
import cz.cvut.fit.calltracker.features.contacts.domain.FavoriteContactsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.core.content.edit

@Singleton
class SharedPrefsFavoriteContactsRepository @Inject constructor(
    @ApplicationContext context: Context
) : FavoriteContactsRepository {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val favoritesFlow = MutableStateFlow(readFavorites())

    override fun observeFavoriteLookupKeys(): Flow<Set<String>> = favoritesFlow.asStateFlow()

    override suspend fun toggleFavorite(lookupKey: String) {
        if (lookupKey.isBlank()) return

        val current = favoritesFlow.value.toMutableSet()
        if (!current.add(lookupKey)) {
            current.remove(lookupKey)
        }

        prefs.edit {
            putStringSet(KEY_FAVORITES, current)
        }

        favoritesFlow.value = current.toSet()
    }

    private fun readFavorites(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet()
    }

    private companion object {
        const val PREFS_NAME = "contact_preferences"
        const val KEY_FAVORITES = "favorite_lookup_keys"
    }
}