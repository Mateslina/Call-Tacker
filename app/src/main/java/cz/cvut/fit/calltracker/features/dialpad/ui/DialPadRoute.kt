package cz.cvut.fit.calltracker.features.dialpad.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import cz.cvut.fit.calltracker.core.access.AppAccessViewModel
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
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
    val accessViewModel: AppAccessViewModel = hiltViewModel()

    val requester = rememberAppPermissionRequester { permission, granted ->
        when (permission) {
            AppPermission.ReadContacts -> {
                viewModel.onEvent(DialPadUiEvent.ContactsPermissionResult(granted))
            }

            AppPermission.CallPhone -> {
                viewModel.onEvent(DialPadUiEvent.CallPermissionResult(granted))
            }

            AppPermission.WriteContacts,
            AppPermission.ReadCallLog,
            AppPermission.WriteCallLog,
            AppPermission.PostNotifications,
            AppPermission.DefaultDialerRole -> Unit
        }

        accessViewModel.refresh()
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
                    requester.request(effect.permission)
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