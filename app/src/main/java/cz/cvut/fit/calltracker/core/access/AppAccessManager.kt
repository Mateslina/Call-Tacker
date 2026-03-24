package cz.cvut.fit.calltracker.core.access

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import cz.cvut.fit.calltracker.core.platform.DefaultDialerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppAccessManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun getState(): AppAccessState {
        return AppAccessState(
            isDefaultDialer = DefaultDialerManager.isAppDefaultDialer(context),
            hasReadPhoneState = hasPermission(Manifest.permission.READ_PHONE_STATE),
            hasReadContacts = hasPermission(Manifest.permission.READ_CONTACTS),
            hasWriteContacts = hasPermission(Manifest.permission.WRITE_CONTACTS),
            hasReadCallLog = hasPermission(Manifest.permission.READ_CALL_LOG),
            hasWriteCallLog = hasPermission(Manifest.permission.WRITE_CALL_LOG),
            hasCallPhone = hasPermission(Manifest.permission.CALL_PHONE),
            hasPostNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                hasPermission(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
        )
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }
}