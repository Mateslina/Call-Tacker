package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.FavoriteContactsRepository
import javax.inject.Inject

class ToggleFavoriteContact @Inject constructor(
    private val repository: FavoriteContactsRepository
) {
    suspend operator fun invoke(lookupKey: String) {
        repository.toggleFavorite(lookupKey)
    }
}