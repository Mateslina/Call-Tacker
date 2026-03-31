package cz.cvut.fit.calltracker.features.settings.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
import cz.cvut.fit.calltracker.core.battery.openAppBatterySettings
import cz.cvut.fit.calltracker.core.battery.openBatteryOptimizationSettings
import cz.cvut.fit.calltracker.core.permissions.openAppSettings
import cz.cvut.fit.calltracker.features.settings.presentation.TimeTrackingSettingsViewModel
import cz.cvut.fit.calltracker.features.timetracking.auth.presentation.TimesmithAuthViewModel

@Composable
fun TimeTrackingSettingsRoute(
    onBackClick: () -> Unit,
    viewModel: TimeTrackingSettingsViewModel = hiltViewModel(),
    authViewModel: TimesmithAuthViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    var showLoginForm by remember { mutableStateOf(false) }

    val permissionRequester = rememberAppPermissionRequester { _, _ ->
        viewModel.refreshPermissionStatus()
    }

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

    LaunchedEffect(authState.isLoggedIn, state.isLoggedInToTimesmith) {
        if (authState.isLoggedIn && !state.isLoggedInToTimesmith) {
            showLoginForm = false
            viewModel.load()
        }
    }

    LaunchedEffect(state.isLoggedInToTimesmith) {
        if (state.isLoggedInToTimesmith) {
            showLoginForm = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
                viewModel.refreshBatteryOptimizationState()
                viewModel.onReturnedFromBatteryOptimizationSettings()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    TimeTrackingSettingsScreen(
        state = state,
        authState = authState,
        snackbarHostState = snackbarHostState,
        showLoginForm = showLoginForm,
        onShowLoginFormChanged = { showLoginForm = it },
        onBackClick = onBackClick,
        onLoginOverlayBackClick = { showLoginForm = false },
        onProjectSelected = viewModel::onProjectSelected,
        onTagToggled = viewModel::onTagToggled,
        onBillableChanged = viewModel::onBillableChanged,
        onAutomaticCallTrackingChanged = viewModel::onAutomaticCallTrackingChanged,
        onBatteryOptimizationPromptCompleted = viewModel::onBatteryOptimizationPromptCompleted,
        onBatteryOptimizationSkipped = viewModel::onBatteryOptimizationSkipped,
        onOpenBatteryOptimizationSettings = {
            openBatteryOptimizationSettings(context)
        },
        onOpenAppBatterySettings = {
            openAppBatterySettings(context)
        },
        onAppThemeModeChanged = viewModel::onAppThemeModeChanged,
        onTimeEntryTitleModeChanged = viewModel::onTimeEntryTitleModeChanged,
        onLogoutClick = {
            showLoginForm = false
            authViewModel.onLoggedOut()
            viewModel.onLogoutClick()
        },
        onClearCacheClick = viewModel::onClearCacheClick,
        onOpenAppSettings = { openAppSettings(context) },
        onGrantPermissionClick = { permission ->
            permissionRequester.request(permission)
        },
        onRefreshMetadataClick = viewModel::refreshMetadata,
        onLoginEmailChanged = authViewModel::onEmailChange,
        onLoginPasswordChanged = authViewModel::onPasswordChange,
        onLoginPasswordVisibilityToggle = authViewModel::onPasswordVisibilityToggle,
        onLoginClick = authViewModel::login,
        onLoginErrorDismiss = authViewModel::clearError
    )
}