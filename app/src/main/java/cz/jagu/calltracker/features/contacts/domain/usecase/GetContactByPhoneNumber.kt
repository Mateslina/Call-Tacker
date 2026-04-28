package cz.jagu.calltracker.features.contacts.domain.usecase

import cz.jagu.calltracker.features.contacts.domain.ContactsRepository
import cz.jagu.calltracker.features.contacts.domain.model.ContactMatch
import javax.inject.Inject

class GetContactByPhoneNumber @Inject constructor(
    private val contactsRepository: ContactsRepository
) {
    suspend operator fun invoke(phoneNumber: String): ContactMatch? {
        if (phoneNumber.isBlank()) return null
        return contactsRepository.getByPhoneNumber(phoneNumber)
    }
}