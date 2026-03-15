package cz.cvut.fit.calltracker.features.dialpad.presentation

import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

sealed interface DialPadUiEvent {
    data object ScreenOpened : DialPadUiEvent

    data class DigitPressed(val digit: String) : DialPadUiEvent
    data object BackspacePressed : DialPadUiEvent
    data object ClearPressed : DialPadUiEvent

    data object CallClicked : DialPadUiEvent

    data class ContactSuggestionClicked(val contact: ContactItem) : DialPadUiEvent
    data class SuggestionCallClicked(val contact: ContactItem) : DialPadUiEvent

    data class ExternalNumberReceived(
        val number: String,
        val shouldAutoPlaceCall: Boolean
    ) : DialPadUiEvent

    data class ContactsPermissionResult(val granted: Boolean) : DialPadUiEvent
    data class CallPermissionResult(val granted: Boolean) : DialPadUiEvent

    data object SimPickerDismissed : DialPadUiEvent
    data class SimSelected(val account: CallAccountItem) : DialPadUiEvent
}