package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import javax.inject.Inject

class ObserveContactsChanges @Inject constructor(
    private val repository: ContactsRepository
) {
    operator fun invoke() = repository.observeContactChanges()
}