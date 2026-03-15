package cz.cvut.fit.calltracker.features.contacts.domain

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import kotlinx.coroutines.flow.Flow

interface ContactsRepository {
    suspend fun getAll(limit: Int): List<ContactItem>
    suspend fun search(query: String, limit: Int): List<ContactItem>
    suspend fun getByLookupKey(lookupKey: String): ContactItem?
    suspend fun getByPhoneNumber(phoneNumber: String): ContactItem?
    suspend fun invalidateCache()
    suspend fun deleteByLookupKey(lookupKey: String): Boolean
    fun observeContactChanges(): Flow<Long>
}