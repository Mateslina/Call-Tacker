package cz.cvut.fit.calltracker.core.permissions.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Stable
class PermissionRequestHandler internal constructor(
    private val context: Context,
    private val requestPermissionInternal: (String) -> Unit
) {
    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun request(permission: String) {
        if (isGranted(permission)) return
        requestPermissionInternal(permission)
    }

    fun requestOrDispatchGranted(
        permission: String,
        onResult: (Boolean) -> Unit
    ) {
        if (isGranted(permission)) {
            onResult(true)
        } else {
            requestPermissionInternal(permission)
        }
    }
}

@Composable
fun rememberPermissionRequestHandler(
    onPermissionResult: (permission: String, granted: Boolean) -> Unit
): PermissionRequestHandler {
    val context = LocalContext.current
    var pendingPermission by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permission = pendingPermission
        pendingPermission = null

        if (permission != null) {
            onPermissionResult(permission, granted)
        }
    }

    return remember(context, launcher) {
        PermissionRequestHandler(
            context = context,
            requestPermissionInternal = { permission ->
                pendingPermission = permission
                launcher.launch(permission)
            }
        )
    }
}