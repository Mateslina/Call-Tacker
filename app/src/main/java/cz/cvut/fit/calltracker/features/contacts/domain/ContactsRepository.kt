package cz.cvut.fit.calltracker.features.contacts.domain

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

interface ContactsRepository {
    suspend fun search(query: String, limit: Int = 50): List<ContactItem>
}