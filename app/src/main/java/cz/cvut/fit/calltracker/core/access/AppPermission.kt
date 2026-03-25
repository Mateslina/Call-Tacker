package cz.cvut.fit.calltracker.core.access

sealed class AppPermission {
    data object ReadContacts : AppPermission()
    data object ReadCallLog : AppPermission()
    data object ReadPhoneState : AppPermission()
    data object PostNotifications : AppPermission()
}