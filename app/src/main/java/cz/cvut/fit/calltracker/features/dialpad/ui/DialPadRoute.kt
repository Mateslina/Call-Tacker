package cz.cvut.fit.calltracker.features.dialpad.ui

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
import cz.cvut.fit.calltracker.features.dialpad.presentation.DialPadUiEffect
import cz.cvut.fit.calltracker.features.dialpad.presentation.DialPadUiEvent
import cz.cvut.fit.calltracker.features.dialpad.presentation.DialPadViewModel

@Composable
fun DialPadRoute(
    contentPadding: PaddingValues,
    viewModel: DialPadViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(DialPadUiEvent.PermissionResult(granted))
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DialPadUiEffect.RequestPermission -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        effect.permission
                    ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        viewModel.onEvent(DialPadUiEvent.PermissionResult(true))
                    } else {
                        permissionLauncher.launch(effect.permission)
                    }
                }
            }
        }
    }

    DialPadScreen(
        contentPadding = contentPadding,
        number = state.enteredNumber,
        onDigit = { viewModel.onEvent(DialPadUiEvent.DigitPressed(it)) },
        onBackspace = { viewModel.onEvent(DialPadUiEvent.BackspacePressed) },
        onClear = { viewModel.onEvent(DialPadUiEvent.ClearPressed) },
        onCallClicked = { viewModel.onEvent(DialPadUiEvent.CallClicked) }
    )
}