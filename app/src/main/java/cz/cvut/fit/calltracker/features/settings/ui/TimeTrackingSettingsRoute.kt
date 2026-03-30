package cz.cvut.fit.calltracker.features.settings.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material3.SnackbarHostState
import cz.cvut.fit.calltracker.core.permissions.openAppSettings
import cz.cvut.fit.calltracker.features.settings.presentation.TimeTrackingSettingsViewModel

@Composable
fun TimeTrackingSettingsRoute(
    onBackClick: () -> Unit,
    viewModel: TimeTrackingSettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onErrorMessageShown()
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onMessageShown()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    TimeTrackingSettingsScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onProjectSelected = viewModel::onProjectSelected,
        onTagToggled = viewModel::onTagToggled,
        onBillableChanged = viewModel::onBillableChanged,
        onAutomaticCallSyncChanged = viewModel::onAutomaticCallSyncChanged,
        onAppThemeModeChanged = viewModel::onAppThemeModeChanged,
        onTimeEntryTitleModeChanged = viewModel::onTimeEntryTitleModeChanged,
        onLogoutClick = viewModel::onLogoutClick,
        onClearCacheClick = viewModel::onClearCacheClick,
        onOpenAppSettings = { openAppSettings(context) },
        onRefreshMetadataClick = viewModel::refreshMetadata
    )
}