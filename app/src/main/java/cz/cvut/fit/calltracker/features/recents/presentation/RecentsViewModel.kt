package cz.cvut.fit.calltracker.features.recents.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.recents.domain.usecase.GetRecentCalls
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecentsViewModel @Inject constructor(
    private val getRecentCalls: GetRecentCalls
) : ViewModel() {

    private val _state = MutableStateFlow(RecentsUiState())
    val state: StateFlow<RecentsUiState> = _state

    private val _effects = Channel<RecentsUiEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onEvent(event: RecentsUiEvent) {
        when (event) {
            RecentsUiEvent.ScreenOpened -> {
                viewModelScope.launch {
                    _effects.send(RecentsUiEffect.RequestPermission(Manifest.permission.READ_CALL_LOG))
                }
            }

            is RecentsUiEvent.PermissionResult -> {
                if (!event.granted) {
                    _state.update { it.copy(message = "READ_CALL_LOG denied") }
                } else {
                    load()
                }
            }

            RecentsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun load(limit: Int = 50) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }
            try {
                val data = getRecentCalls(limit)
                _state.update { it.copy(isLoading = false, items = data) }
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, message = "Failed to load recents") }
            }
        }
    }
}