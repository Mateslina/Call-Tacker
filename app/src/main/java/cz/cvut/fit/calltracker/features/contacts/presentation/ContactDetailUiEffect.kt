package cz.cvut.fit.calltracker.features.contacts.presentation

sealed interface ContactDetailUiEffect {
    data class RequestPermission(val permission: String) : ContactDetailUiEffect
    data object NavigateBackAfterDelete : ContactDetailUiEffect
}