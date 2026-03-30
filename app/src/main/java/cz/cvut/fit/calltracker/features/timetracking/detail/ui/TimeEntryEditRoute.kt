package cz.cvut.fit.calltracker.features.timetracking.detail.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.features.timetracking.detail.presentation.TimeEntryEditViewModel

@Composable
fun TimeEntryEditRoute(
    onBackClick: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TimeEntryEditViewModel = hiltViewModel()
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

    TimeEntryEditScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onRetryClick = viewModel::load,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onStartTimeChanged = viewModel::onStartTimeChanged,
        onEndTimeChanged = viewModel::onEndTimeChanged,
        onProjectSelected = viewModel::onProjectSelected,
        onTagToggled = viewModel::onTagToggled,
        onBillableChanged = viewModel::onBillableChanged,
        onSaveClick = {
            viewModel.onSaveClick(onSaved = onSaved)
        },
        onDeleteClick = {
            viewModel.onDeleteClick(onDeleted = onSaved)
        },
        onRefreshMetadataClick = viewModel::refreshMetadata
    )
}