package cz.cvut.fit.calltracker.features.contacts.domain

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

interface ContactsRepository {
    suspend fun getAll(limit: Int = 300): List<ContactItem>
    suspend fun search(query: String, limit: Int = 300): List<ContactItem>
    suspend fun getByLookupKey(lookupKey: String): ContactItem?
}