package cz.cvut.fit.calltracker.features.dialpad.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
import cz.cvut.fit.calltracker.features.dialpad.presentation.DialPadUiEffect
import cz.cvut.fit.calltracker.features.dialpad.presentation.DialPadUiEvent
import cz.cvut.fit.calltracker.features.dialpad.presentation.DialPadViewModel

@Composable
fun DialPadRoute(
    contentPadding: PaddingValues,
    initialNumber: String = "",
    shouldAutoPlaceCall: Boolean = false,
    onExternalNumberHandled: () -> Unit = {},
    viewModel: DialPadViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var requestedPermission by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        when (requestedPermission) {
            Manifest.permission.READ_CONTACTS ->
                viewModel.onEvent(DialPadUiEvent.ContactsPermissionResult(granted))

            Manifest.permission.CALL_PHONE ->
                viewModel.onEvent(DialPadUiEvent.CallPermissionResult(granted))
        }

        requestedPermission = null
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(DialPadUiEvent.ScreenOpened)
    }

    LaunchedEffect(initialNumber, shouldAutoPlaceCall) {
        if (initialNumber.isBlank()) return@LaunchedEffect

        viewModel.onEvent(
            DialPadUiEvent.ExternalNumberReceived(
                number = initialNumber,
                shouldAutoPlaceCall = shouldAutoPlaceCall
            )
        )
        onExternalNumberHandled()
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
                        when (effect.permission) {
                            Manifest.permission.READ_CONTACTS ->
                                viewModel.onEvent(DialPadUiEvent.ContactsPermissionResult(true))

                            Manifest.permission.CALL_PHONE ->
                                viewModel.onEvent(DialPadUiEvent.CallPermissionResult(true))
                        }
                    } else {
                        requestedPermission = effect.permission
                        permissionLauncher.launch(effect.permission)
                    }
                }
            }
        }
    }

    DialPadScreen(
        contentPadding = contentPadding,
        number = state.enteredNumber,
        suggestions = state.suggestions,
        onDigit = { viewModel.onEvent(DialPadUiEvent.DigitPressed(it)) },
        onBackspace = { viewModel.onEvent(DialPadUiEvent.BackspacePressed) },
        onClear = { viewModel.onEvent(DialPadUiEvent.ClearPressed) },
        onCallClicked = { viewModel.onEvent(DialPadUiEvent.CallClicked) },
        onSuggestionClick = { viewModel.onEvent(DialPadUiEvent.ContactSuggestionClicked(it)) },
        onSuggestionCallClick = { viewModel.onEvent(DialPadUiEvent.SuggestionCallClicked(it)) }
    )

    if (state.showSimPicker) {
        SimPickerBottomSheet(
            options = state.simOptions,
            onDismiss = {
                viewModel.onEvent(DialPadUiEvent.SimPickerDismissed)
            },
            onSelect = { account ->
                viewModel.onEvent(DialPadUiEvent.SimSelected(account))
            }
        )
    }
}