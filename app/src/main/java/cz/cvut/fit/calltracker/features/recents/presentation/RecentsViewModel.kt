package cz.cvut.fit.calltracker.features.recents.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PlaceCallWithAccount
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PrepareCall
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContactByPhoneNumber
import cz.cvut.fit.calltracker.features.recents.domain.usecase.DeleteRecentCall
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
    private val deleteRecentCall: DeleteRecentCall,
    private val getContactByPhoneNumber: GetContactByPhoneNumber,
    private val prepareCall: PrepareCall,
    private val placeCallWithAccount: PlaceCallWithAccount
) : ViewModel() {

    private val _state = MutableStateFlow(RecentsUiState())
    val state: StateFlow<RecentsUiState> = _state

    private val _effects = Channel<RecentsUiEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var pendingCallNumber: String? = null
    private var pendingOpenContactNumber: String? = null
    private var pendingDeleteCallLogId: String? = null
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

            is RecentsUiEvent.OpenContactDetailRequested -> {
                val number = event.number.trim()
                if (number.isBlank()) {
                    _state.update { it.copy(message = "Phone number not available") }
                    return
                }

                pendingOpenContactNumber = number

                viewModelScope.launch {
                    _effects.send(
                        RecentsUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS)
                    )
                }
            }

            is RecentsUiEvent.DeleteRecentRequested -> {
                val callLogId = event.callLogId.trim()
                if (callLogId.isBlank()) return

                pendingDeleteCallLogId = callLogId

                viewModelScope.launch {
                    _effects.send(
                        RecentsUiEffect.RequestPermission(Manifest.permission.WRITE_CALL_LOG)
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

            is RecentsUiEvent.ReadContactsPermissionResult -> {
                if (!event.granted) {
                    pendingOpenContactNumber = null
                    _state.update { it.copy(message = "READ_CONTACTS denied") }
                    return
                }

                openResolvedContact()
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

                    PreparedCall.Emergency -> {
                        pendingCallNumber = null
                        placeCallWithAccount(number, null)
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

            is RecentsUiEvent.WriteCallLogPermissionResult -> {
                if (!event.granted) {
                    pendingDeleteCallLogId = null
                    _state.update { it.copy(message = "WRITE_CALL_LOG denied") }
                    return
                }

                deletePendingRecent()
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

    private fun openResolvedContact() {
        viewModelScope.launch {
            val number = pendingOpenContactNumber
            pendingOpenContactNumber = null

            if (number.isNullOrBlank()) {
                _state.update { it.copy(message = "Phone number not available") }
                return@launch
            }

            try {
                val contact = getContactByPhoneNumber(number)

                if (contact != null) {
                    _effects.send(RecentsUiEffect.OpenContactDetail(contact.lookupKey))
                } else {
                    _state.update { it.copy(message = "Contact not found for this number") }
                }
            } catch (_: Exception) {
                _state.update { it.copy(message = "Failed to open contact detail") }
            }
        }
    }

    private fun deletePendingRecent() {
        viewModelScope.launch {
            val callLogId = pendingDeleteCallLogId
            pendingDeleteCallLogId = null

            if (callLogId.isNullOrBlank()) {
                _state.update { it.copy(message = "Recent entry not found") }
                return@launch
            }

            try {
                val deleted = deleteRecentCall(callLogId)

                if (deleted) {
                    _state.update {
                        it.copy(
                            items = it.items.filterNot { entry -> entry.id == callLogId },
                            message = "Recent entry deleted"
                        )
                    }
                } else {
                    _state.update { it.copy(message = "Failed to delete recent entry") }
                }
            } catch (_: Exception) {
                _state.update { it.copy(message = "Failed to delete recent entry") }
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