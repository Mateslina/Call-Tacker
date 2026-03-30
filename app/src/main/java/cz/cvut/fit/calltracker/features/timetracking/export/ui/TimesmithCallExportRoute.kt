package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.features.timetracking.auth.presentation.TimesmithAuthUiState
import cz.cvut.fit.calltracker.features.timetracking.auth.presentation.TimesmithAuthViewModel
import cz.cvut.fit.calltracker.features.timetracking.export.presentation.TimesmithCallExportViewModel

@Composable
fun TimesmithCallExportRoute(
    onBackClick: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TimesmithCallExportViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onErrorMessageShown()
    }

    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onSavedMessageShown()
    }

    LaunchedEffect(state.saveCompleted) {
        if (state.saveCompleted) {
            viewModel.onSaveCompletedHandled()
            onSaved()
        }
    }

    if (state.requiresLogin) {
        val authViewModel: TimesmithAuthViewModel = hiltViewModel()
        val authState by authViewModel.uiState.collectAsStateWithLifecycle()

        LaunchedEffect(authState.isLoggedIn, state.requiresLogin) {
            if (authState.isLoggedIn && state.requiresLogin) {
                viewModel.load()
            }
        }

        TimesmithCallExportScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            authState = authState,
            onBackClick = onBackClick,
            onRetryClick = viewModel::load,
            onDescriptionChanged = viewModel::onDescriptionChanged,
            onProjectSelected = viewModel::onProjectSelected,
            onTagToggled = viewModel::onTagToggled,
            onBillableChanged = viewModel::onBillableChanged,
            onSaveClick = viewModel::onSaveClick,
            onCallSelectionToggled = viewModel::onCallSelectionToggled,
            onSelectAllPending = viewModel::onSelectAllPending,
            onUnselectAllPending = viewModel::onUnselectAllPending,
            onLoginEmailChanged = authViewModel::onEmailChange,
            onLoginPasswordChanged = authViewModel::onPasswordChange,
            onLoginPasswordVisibilityToggle = authViewModel::onPasswordVisibilityToggle,
            onLoginClick = authViewModel::login,
            onLoginErrorDismiss = authViewModel::clearError,
            onRefreshMetadataClick = viewModel::refreshMetadata
        )
    } else {
        TimesmithCallExportScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            authState = TimesmithAuthUiState(isLoggedIn = true),
            onBackClick = onBackClick,
            onRetryClick = viewModel::load,
            onDescriptionChanged = viewModel::onDescriptionChanged,
            onProjectSelected = viewModel::onProjectSelected,
            onTagToggled = viewModel::onTagToggled,
            onBillableChanged = viewModel::onBillableChanged,
            onSaveClick = viewModel::onSaveClick,
            onCallSelectionToggled = viewModel::onCallSelectionToggled,
            onSelectAllPending = viewModel::onSelectAllPending,
            onUnselectAllPending = viewModel::onUnselectAllPending,
            onLoginEmailChanged = {},
            onLoginPasswordChanged = {},
            onLoginPasswordVisibilityToggle = {},
            onLoginClick = {},
            onLoginErrorDismiss = {},
            onRefreshMetadataClick = viewModel::refreshMetadata
        )
    }
}