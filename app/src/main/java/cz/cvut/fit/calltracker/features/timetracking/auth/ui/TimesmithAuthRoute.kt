package cz.cvut.fit.calltracker.features.timetracking.auth.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.features.timetracking.auth.presentation.TimesmithAuthViewModel

@Composable
fun TimesmithAuthRoute(
    contentPadding: PaddingValues = PaddingValues(),
    showTopBar: Boolean,
    onBackClick: (() -> Unit)?,
    onLoggedIn: (() -> Unit)? = null,
    viewModel: TimesmithAuthViewModel = hiltViewModel()
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value

    LaunchedEffect(state.isLoggedIn) {
        if (state.isLoggedIn) {
            onLoggedIn?.invoke()
        }
    }

    TimesmithAuthScreen(
        state = state,
        contentPadding = contentPadding,
        showTopBar = showTopBar,
        onBackClick = onBackClick,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onPasswordVisibilityToggle = viewModel::onPasswordVisibilityToggle,
        onLoginClick = viewModel::login,
        onDismissError = viewModel::clearError
    )
}