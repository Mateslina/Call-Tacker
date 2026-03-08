package cz.cvut.fit.calltracker.features.dialpad.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.dialpad.domain.usecase.PlaceCall
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DialPadViewModel @Inject constructor(
    private val placeCall: PlaceCall
) : ViewModel() {

    private val _state = MutableStateFlow(DialPadUiState())
    val state: StateFlow<DialPadUiState> = _state

    private val _effects = Channel<DialPadUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onEvent(event: DialPadUiEvent) {
        when (event) {

            is DialPadUiEvent.DigitPressed ->
                _state.update { it.copy(enteredNumber = it.enteredNumber + event.digit) }

            DialPadUiEvent.BackspacePressed ->
                _state.update { it.copy(enteredNumber = it.enteredNumber.dropLast(1)) }

            DialPadUiEvent.ClearPressed ->
                _state.update { it.copy(enteredNumber = "") }

            DialPadUiEvent.CallClicked -> {
                viewModelScope.launch {
                    _effects.send(
                        DialPadUiEffect.RequestPermission(Manifest.permission.CALL_PHONE)
                    )
                }
            }

            is DialPadUiEvent.PermissionResult -> {
                if (event.granted) {
                    placeCall(_state.value.enteredNumber)
                }
            }
        }
    }
}