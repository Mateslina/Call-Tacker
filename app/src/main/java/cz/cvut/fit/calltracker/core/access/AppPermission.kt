package cz.cvut.fit.calltracker.core.access

sealed interface AppPermission {
    data object ReadContacts : AppPermission
    data object WriteContacts : AppPermission
    data object ReadCallLog : AppPermission
    data object WriteCallLog : AppPermission
    data object CallPhone : AppPermission
    data object PostNotifications : AppPermission
    data object DefaultDialerRole : AppPermission
}