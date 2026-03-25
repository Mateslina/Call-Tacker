package cz.cvut.fit.calltracker.core.access

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppAccessManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun getState(): AppAccessState {
        return AppAccessState(
            hasReadPhoneState = hasPermission(Manifest.permission.READ_PHONE_STATE),
            hasReadContacts = hasPermission(Manifest.permission.READ_CONTACTS),
            hasReadCallLog = hasPermission(Manifest.permission.READ_CALL_LOG),
            hasPostNotifications = hasPostNotificationsPermission()
        )
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasPostNotificationsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }
}