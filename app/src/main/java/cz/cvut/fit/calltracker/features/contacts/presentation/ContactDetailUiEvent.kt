package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface ContactDetailUiEvent {
    data class ScreenOpened(val lookupKey: String) : ContactDetailUiEvent
    data class ContactsPermissionResult(val granted: Boolean) : ContactDetailUiEvent
    data object CallClicked : ContactDetailUiEvent
    data class CallPermissionResult(val granted: Boolean) : ContactDetailUiEvent
    data object DeleteClicked : ContactDetailUiEvent
    data class WriteContactsPermissionResult(val granted: Boolean) : ContactDetailUiEvent
    data object RefreshRequested : ContactDetailUiEvent
    data object MessageShown : ContactDetailUiEvent
}