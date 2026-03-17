package cz.cvut.fit.calltracker.core.access.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.access.AppPermissionRequestManager
import cz.cvut.fit.calltracker.core.platform.DefaultDialerManager

@Stable
class AppPermissionRequester internal constructor(
    private val launchRuntimePermission: (AppPermission, String) -> Unit,
    private val launchDefaultDialer: (Intent) -> Unit
) {
    fun request(permission: AppPermission, onUnavailable: (() -> Unit)? = null) {
        when (permission) {
            AppPermission.DefaultDialerRole -> {
                val intent = pendingDefaultDialerIntentProvider()
                if (intent != null) {
                    launchDefaultDialer(intent)
                } else {
                    onUnavailable?.invoke()
                }
            }

            else -> {
                val manifestPermission = AppPermissionRequestManager.toManifestPermission(permission)
                if (manifestPermission != null) {
                    launchRuntimePermission(permission, manifestPermission)
                } else {
                    onUnavailable?.invoke()
                }
            }
        }
    }

    internal companion object {
        var pendingDefaultDialerIntentProvider: () -> Intent? = { null }
    }
}

@Composable
fun rememberAppPermissionRequester(
    onResult: (AppPermission, Boolean) -> Unit
): AppPermissionRequester {
    val context = LocalContext.current
    var pendingPermission by remember { mutableStateOf<AppPermission?>(null) }

    AppPermissionRequester.pendingDefaultDialerIntentProvider = {
        DefaultDialerManager.createRequestIntent(context)
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permission = pendingPermission
        pendingPermission = null
        if (permission != null) {
            onResult(permission, granted)
        }
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onResult(AppPermission.DefaultDialerRole, true)
    }

    return remember(runtimePermissionLauncher, defaultDialerLauncher) {
        AppPermissionRequester(
            launchRuntimePermission = { permission, manifestPermission ->
                pendingPermission = permission
                runtimePermissionLauncher.launch(manifestPermission)
            },
            launchDefaultDialer = { intent ->
                defaultDialerLauncher.launch(intent)
            }
        )
    }
}