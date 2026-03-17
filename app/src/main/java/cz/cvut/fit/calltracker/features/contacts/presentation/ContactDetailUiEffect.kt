package cz.cvut.fit.calltracker.features.contacts.presentation

import cz.cvut.fit.calltracker.core.access.AppPermission

sealed interface ContactDetailUiEffect {
    data class RequestPermission(val permission: AppPermission) : ContactDetailUiEffect
    data object NavigateBackAfterDelete : ContactDetailUiEffect
}