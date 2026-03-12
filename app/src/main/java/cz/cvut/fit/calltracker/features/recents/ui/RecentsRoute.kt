package cz.cvut.fit.calltracker.features.recents.ui

import android.Manifest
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
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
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

    val readCallLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.ReadCallLogPermissionResult(granted))
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.CallPermissionResult(granted))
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
                        when (effect.permission) {
                            Manifest.permission.READ_CALL_LOG ->
                                viewModel.onEvent(RecentsUiEvent.ReadCallLogPermissionResult(true))

                            Manifest.permission.CALL_PHONE ->
                                viewModel.onEvent(RecentsUiEvent.CallPermissionResult(true))
                        }
                    } else {
                        when (effect.permission) {
                            Manifest.permission.READ_CALL_LOG ->
                                readCallLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)

                            Manifest.permission.CALL_PHONE ->
                                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                        }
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

    if (state.showSimPicker) {
        SimPickerBottomSheet(
            options = state.simOptions,
            onDismiss = {
                viewModel.onEvent(RecentsUiEvent.SimPickerDismissed)
            },
            onSelect = { account ->
                viewModel.onEvent(RecentsUiEvent.SimSelected(account))
            }
        )
    }
}