package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import javax.inject.Inject

class InvalidateContactsCache @Inject constructor(
    private val repository: ContactsRepository
) {
    suspend operator fun invoke() {
        repository.invalidateCache()
    }
}