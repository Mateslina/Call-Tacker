package cz.cvut.fit.calltracker.features.recents.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PlaceCallWithAccount
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PrepareCall
import cz.cvut.fit.calltracker.features.recents.domain.usecase.GetRecentCalls
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RecentsViewModel @Inject constructor(
    private val getRecentCalls: GetRecentCalls,
    private val prepareCall: PrepareCall,
    private val placeCallWithAccount: PlaceCallWithAccount
) : ViewModel() {

    private val _state = MutableStateFlow(RecentsUiState())
    val state: StateFlow<RecentsUiState> = _state

    private val _effects = Channel<RecentsUiEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var pendingCallNumber: String? = null
    private var hasLoadedOnce = false

    fun onEvent(event: RecentsUiEvent) {
        when (event) {
            RecentsUiEvent.ScreenOpened -> {
                if (hasLoadedOnce && _state.value.items.isNotEmpty()) return

                viewModelScope.launch {
                    _effects.send(
                        RecentsUiEffect.RequestPermission(Manifest.permission.READ_CALL_LOG)
                    )
                }
            }

            is RecentsUiEvent.CallClicked -> {
                val number = event.number.trim()
                if (number.isBlank()) return

                pendingCallNumber = number

                viewModelScope.launch {
                    _effects.send(
                        RecentsUiEffect.RequestPermission(Manifest.permission.CALL_PHONE)
                    )
                }
            }

            is RecentsUiEvent.FilterSelected -> {
                _state.update { it.copy(selectedFilter = event.filter) }
            }

            is RecentsUiEvent.ReadCallLogPermissionResult -> {
                if (event.granted) {
                    load()
                } else {
                    _state.update { it.copy(message = "READ_CALL_LOG denied") }
                }
            }

            is RecentsUiEvent.CallPermissionResult -> {
                if (!event.granted) {
                    pendingCallNumber = null
                    _state.update { it.copy(message = "CALL_PHONE denied") }
                    return
                }

                val number = pendingCallNumber
                if (number.isNullOrBlank()) {
                    pendingCallNumber = null
                    return
                }

                when (val result = prepareCall(number)) {
                    is PreparedCall.Ready -> {
                        pendingCallNumber = null
                        placeCallWithAccount(number, result.accountHandle)
                    }

                    is PreparedCall.NeedsAccountSelection -> {
                        _state.update {
                            it.copy(
                                showSimPicker = true,
                                simOptions = result.options
                            )
                        }
                    }
                }
            }

            RecentsUiEvent.SimPickerDismissed -> {
                pendingCallNumber = null
                _state.update {
                    it.copy(
                        showSimPicker = false,
                        simOptions = emptyList()
                    )
                }
            }

            is RecentsUiEvent.SimSelected -> {
                val number = pendingCallNumber
                pendingCallNumber = null

                if (number.isNullOrBlank()) {
                    _state.update {
                        it.copy(
                            showSimPicker = false,
                            simOptions = emptyList()
                        )
                    }
                    return
                }

                placeCallWithAccount(number, event.account.handle)

                _state.update {
                    it.copy(
                        showSimPicker = false,
                        simOptions = emptyList()
                    )
                }
            }

            RecentsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun load(limit: Int = 50) {
        if (_state.value.isLoading) return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }

            try {
                val data = getRecentCalls(limit)
                hasLoadedOnce = true
                _state.update {
                    it.copy(
                        isLoading = false,
                        items = data
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = "Failed to load recents"
                    )
                }
            }
        }
    }
}