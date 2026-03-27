package cz.cvut.fit.calltracker.features.timetracking.settings.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.features.timetracking.settings.presentation.TimeTrackingSettingsViewModel

@Composable
fun TimeTrackingSettingsRoute(
    onBackClick: () -> Unit,
    viewModel: TimeTrackingSettingsViewModel = hiltViewModel()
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

    TimeTrackingSettingsScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onRetryClick = viewModel::load,
        onProjectSelected = viewModel::onProjectSelected,
        onTagToggled = viewModel::onTagToggled,
        onBillableChanged = viewModel::onBillableChanged,
        onAutomaticCallSyncChanged = viewModel::onAutomaticCallSyncChanged,
        onSaveClick = viewModel::onSaveClick
    )
}