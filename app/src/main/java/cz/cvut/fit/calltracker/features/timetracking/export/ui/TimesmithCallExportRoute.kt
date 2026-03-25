package cz.cvut.fit.calltracker.features.timetracking.export.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TimesmithCallExportRoute(
    onBackClick: () -> Unit,
    onRequireLogin: () -> Unit,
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

    LaunchedEffect(state.requiresLogin) {
        if (state.requiresLogin) {
            viewModel.onLoginNavigationHandled()
            onRequireLogin()
        }
    }

    LaunchedEffect(state.saveCompleted) {
        if (state.saveCompleted) {
            viewModel.onSaveCompletedHandled()
            onSaved()
        }
    }

    TimesmithCallExportScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onRetryClick = viewModel::load,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onProjectSelected = viewModel::onProjectSelected,
        onTagToggled = viewModel::onTagToggled,
        onBillableChanged = viewModel::onBillableChanged,
        onSaveClick = viewModel::onSaveClick
    )
}