package cz.cvut.fit.calltracker.features.dialpad.presentation

import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

data class DialPadUiState(
    val enteredNumber: String = "",
    val suggestions: List<ContactItem> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val showSimPicker: Boolean = false,
    val simOptions: List<CallAccountItem> = emptyList()
)