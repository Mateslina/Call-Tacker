package cz.cvut.fit.calltracker.features.contacts.presentation

import cz.cvut.fit.calltracker.core.access.AppPermission

sealed interface ContactsUiEffect {
    data class RequestPermission(val permission: AppPermission) : ContactsUiEffect
}