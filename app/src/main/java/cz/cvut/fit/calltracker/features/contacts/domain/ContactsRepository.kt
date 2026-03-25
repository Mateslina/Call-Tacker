package cz.cvut.fit.calltracker.features.contacts.domain

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactMatch

interface ContactsRepository {
    suspend fun getByPhoneNumber(phoneNumber: String): ContactMatch?
}