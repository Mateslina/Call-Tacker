package cz.cvut.fit.calltracker.features.contacts.presentation

import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

data class SearchContactsUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val hasReadContactsPermission: Boolean = false,
    val items: List<ContactItem> = emptyList(),
    val message: String? = null
)