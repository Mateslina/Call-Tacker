package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import javax.inject.Inject

class GetContactByLookupKey @Inject constructor(
    private val repo: ContactsRepository
) {
    suspend operator fun invoke(lookupKey: String) =
        repo.getByLookupKey(lookupKey)
}