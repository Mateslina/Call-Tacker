package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.FavoriteContactsRepository
import javax.inject.Inject

class ObserveFavoriteLookupKeys @Inject constructor(
    private val repository: FavoriteContactsRepository
) {
    operator fun invoke() = repository.observeFavoriteLookupKeys()
}