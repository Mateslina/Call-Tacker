package cz.cvut.fit.calltracker.core.access.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.access.AppPermissionRequestManager

@Stable
class AppPermissionRequester internal constructor(
    private val launchRuntimePermissions: (AppPermission, List<String>) -> Unit,
    private val permissionRequestManager: AppPermissionRequestManager
) {
    fun request(permission: AppPermission, onUnavailable: (() -> Unit)? = null) {
        val manifestPermissions = permissionRequestManager.getPermissions(permission)

        if (manifestPermissions.isNotEmpty()) {
            launchRuntimePermissions(permission, manifestPermissions)
        } else {
            onUnavailable?.invoke()
        }
    }
}

@Composable
fun rememberAppPermissionRequester(
    onResult: (AppPermission, Boolean) -> Unit
): AppPermissionRequester {
    var pendingPermission by remember { mutableStateOf<AppPermission?>(null) }
    val permissionRequestManager = remember { AppPermissionRequestManager() }

    val runtimePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val permission = pendingPermission
        pendingPermission = null

        if (permission != null) {
            val granted = result.values.all { it }
            onResult(permission, granted)
        }
    }

    return remember(runtimePermissionsLauncher, permissionRequestManager) {
        AppPermissionRequester(
            launchRuntimePermissions = { permission, manifestPermissions ->
                pendingPermission = permission
                runtimePermissionsLauncher.launch(manifestPermissions.toTypedArray())
            },
            permissionRequestManager = permissionRequestManager
        )
    }
}