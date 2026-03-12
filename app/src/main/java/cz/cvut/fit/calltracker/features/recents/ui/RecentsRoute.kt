package cz.cvut.fit.calltracker.features.recents.ui

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEffect
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEvent
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsViewModel

@Composable
fun RecentsRoute(
    contentPadding: PaddingValues,
    viewModel: RecentsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.PermissionResult(granted))
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(RecentsUiEvent.ScreenOpened)
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RecentsUiEffect.RequestPermission -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        effect.permission
                    ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        viewModel.onEvent(RecentsUiEvent.PermissionResult(true))
                    } else {
                        permissionLauncher.launch(effect.permission)
                    }
                }
            }
        }
    }

    RecentsScreen(
        contentPadding = contentPadding,
        state = state,
        onCallClick = { viewModel.onEvent(RecentsUiEvent.CallClicked(it)) },
        onFilterSelected = { viewModel.onEvent(RecentsUiEvent.FilterSelected(it)) },
        onMessageShown = { viewModel.onEvent(RecentsUiEvent.MessageShown) }
    )
}