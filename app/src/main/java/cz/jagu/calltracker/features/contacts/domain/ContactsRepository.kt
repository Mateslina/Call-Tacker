package cz.jagu.calltracker.features.contacts.domain

import cz.jagu.calltracker.features.contacts.domain.model.ContactMatch

interface ContactsRepository {
    suspend fun getByPhoneNumber(phoneNumber: String): ContactMatch?
}