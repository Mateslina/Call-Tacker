package cz.cvut.fit.calltracker.features.contacts.presentation

import cz.cvut.fit.calltracker.core.access.AppPermission

sealed interface SearchContactsUiEffect {
    data class RequestPermission(val permission: AppPermission) : SearchContactsUiEffect
}