package cz.cvut.fit.calltracker.features.contacts.domain.usecase

import cz.cvut.fit.calltracker.features.contacts.domain.ContactsRepository
import javax.inject.Inject

class GetContactByPhoneNumber @Inject constructor(
    private val repo: ContactsRepository
) {
    suspend operator fun invoke(phoneNumber: String) =
        repo.getByPhoneNumber(phoneNumber)
}