package cz.cvut.fit.calltracker.core.access

import android.Manifest
import android.os.Build

class AppPermissionRequestManager {

    fun getPermissions(permission: AppPermission): List<String> {
        return when (permission) {
            AppPermission.ReadContacts -> listOf(
                Manifest.permission.READ_CONTACTS
            )

            AppPermission.ReadCallLog -> listOf(
                Manifest.permission.READ_CALL_LOG
            )

            AppPermission.ReadPhoneState -> listOf(
                Manifest.permission.READ_PHONE_STATE
            )

            AppPermission.PostNotifications -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    listOf(Manifest.permission.POST_NOTIFICATIONS)
                } else emptyList()
            }
        }
    }
}