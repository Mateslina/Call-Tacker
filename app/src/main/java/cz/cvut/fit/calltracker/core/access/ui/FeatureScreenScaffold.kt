package cz.cvut.fit.calltracker.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cz.cvut.fit.calltracker.core.permissions.ui.PermissionGate
import cz.cvut.fit.calltracker.core.platform.ui.DefaultDialerNoticeHost

@Composable
fun FeatureScreenScaffold(
    contentPadding: PaddingValues,
    permissionGranted: Boolean = true,
    permissionTitle: String = "",
    permissionDescription: String = "",
    onRequestPermission: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    refreshOnResume: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var showDefaultDialerNotice by mutableStateOf(false)

    DisposableEffect(lifecycleOwner, refreshOnResume) {
        if (refreshOnResume == null) {
            onDispose { }
        } else {
            var skipInitialResume = true

            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    if (skipInitialResume) {
                        skipInitialResume = false
                    } else {
                        refreshOnResume()
                    }
                }
            }

            lifecycleOwner.lifecycle.addObserver(observer)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    val effectiveContentPadding = contentPadding.withExtraTop(
        if (showDefaultDialerNotice) 112.dp else 0.dp
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (!permissionGranted && onRequestPermission != null && onOpenSettings != null) {
            PermissionGate(
                title = permissionTitle,
                description = permissionDescription,
                onRequest = onRequestPermission,
                onOpenSettings = onOpenSettings
            )
        } else {
            content(effectiveContentPadding)
        }

        DefaultDialerNoticeHost(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    start = 16.dp,
                    top = contentPadding.calculateTopPadding() + 12.dp,
                    end = 16.dp
                ),
            onVisibilityChanged = { visible ->
                showDefaultDialerNotice = visible
            }
        )
    }
}