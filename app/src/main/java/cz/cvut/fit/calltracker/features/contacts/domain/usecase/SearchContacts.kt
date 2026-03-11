package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import javax.inject.Inject

class SearchContacts @Inject constructor(
    private val repo: ContactsRepository
) {
    suspend operator fun invoke(query: String, limit: Int = 300) =
        repo.search(query, limit)
}