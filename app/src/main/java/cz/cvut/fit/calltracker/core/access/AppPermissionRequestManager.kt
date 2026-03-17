package cz.cvut.fit.calltracker.core.access

import android.Manifest

object AppPermissionRequestManager {

    fun toManifestPermission(permission: AppPermission): String? {
        return when (permission) {
            AppPermission.ReadContacts -> Manifest.permission.READ_CONTACTS
            AppPermission.WriteContacts -> Manifest.permission.WRITE_CONTACTS
            AppPermission.ReadCallLog -> Manifest.permission.READ_CALL_LOG
            AppPermission.WriteCallLog -> Manifest.permission.WRITE_CALL_LOG
            AppPermission.CallPhone -> Manifest.permission.CALL_PHONE
            AppPermission.PostNotifications -> Manifest.permission.POST_NOTIFICATIONS
            AppPermission.DefaultDialerRole -> null
        }
    }
}