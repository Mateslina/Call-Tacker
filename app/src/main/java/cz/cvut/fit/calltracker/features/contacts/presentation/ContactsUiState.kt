package cz.cvut.fit.calltracker.features.contacts.presentation

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

data class ContactsUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val items: List<ContactItem> = emptyList(),
    val message: String? = null
)