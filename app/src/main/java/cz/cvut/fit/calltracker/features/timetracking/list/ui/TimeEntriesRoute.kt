package cz.cvut.fit.calltracker.features.timetracking.list.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.features.timetracking.list.presentation.TimeEntriesViewModel

@Composable
fun TimeEntriesRoute(
    contentPadding: PaddingValues,
    onOpenSettings: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenGroupEdit: (
        primaryEntryId: String,
        entryIds: List<String>,
        groupTitle: String,
        groupStartTime: String,
        groupEndTime: String,
        groupDurationSeconds: Long
    ) -> Unit,
    viewModel: TimeEntriesViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onErrorMessageShown()
    }

    TimeEntriesScreen(
        state = state,
        contentPadding = contentPadding,
        snackbarHostState = snackbarHostState,
        onRefresh = viewModel::onPullToRefresh,
        onRetry = viewModel::refresh,
        onOpenSettings = onOpenSettings,
        onOpenEntry = onOpenEntry,
        onOpenGroupEdit = onOpenGroupEdit,
        onLoadMore = viewModel::loadMoreIfNeeded,
        onSearchQueryChanged = viewModel::onSearchQueryChanged
    )
}
