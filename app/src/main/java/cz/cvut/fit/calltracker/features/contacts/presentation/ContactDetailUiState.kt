package cz.cvut.fit.calltracker.features.contacts.presentation

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

data class ContactDetailUiState(
    val isLoading: Boolean = false,
    val hasReadContactsPermission: Boolean = false,
    val contact: ContactItem? = null,
    val message: String? = null
)