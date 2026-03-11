package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import javax.inject.Inject

class GetContacts @Inject constructor(
    private val repo: ContactsRepository
) {
    suspend operator fun invoke(limit: Int = 300) =
        repo.getAll(limit)
}