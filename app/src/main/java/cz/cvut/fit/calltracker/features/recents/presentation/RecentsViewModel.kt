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

    companion object {
        private const val PAGE_SIZE = 50
    }

    private val _state = MutableStateFlow(RecentsUiState())
    val state: StateFlow<RecentsUiState> = _state

    private val _effects = Channel<RecentsUiEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var pendingCallNumber: String? = null
    private var pendingOpenContactNumber: String? = null
    private var pendingDeleteCallLogIds: List<String> = emptyList()
    private var hasLoadedOnce = false
    private var currentLimit = PAGE_SIZE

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

            is RecentsUiEvent.DeleteRecentGroupRequested -> {
                val ids = event.callLogIds
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()

                if (ids.isEmpty()) return

                pendingDeleteCallLogIds = ids

                viewModelScope.launch {
                    _effects.send(
                        RecentsUiEffect.RequestPermission(Manifest.permission.WRITE_CALL_LOG)
                    )
                }
            }

            RecentsUiEvent.LoadMoreClicked -> {
                if (_state.value.isLoading || _state.value.isLoadingMore || !_state.value.canLoadMore) {
                    return
                }
                load(limit = currentLimit + PAGE_SIZE, isLoadMore = true)
            }

            is RecentsUiEvent.FilterSelected -> {
                _state.update { it.copy(selectedFilter = event.filter) }
            }

            is RecentsUiEvent.ReadCallLogPermissionResult -> {
                if (event.granted) {
                    load(limit = PAGE_SIZE, isLoadMore = false)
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
                    pendingDeleteCallLogIds = emptyList()
                    _state.update { it.copy(message = "WRITE_CALL_LOG denied") }
                    return
                }

                deletePendingRecents()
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

    private fun deletePendingRecents() {
        viewModelScope.launch {
            val callLogIds = pendingDeleteCallLogIds
            pendingDeleteCallLogIds = emptyList()

            if (callLogIds.isEmpty()) {
                _state.update { it.copy(message = "Recent entries not found") }
                return@launch
            }

            try {
                var deletedCount = 0

                callLogIds.forEach { callLogId ->
                    val deleted = deleteRecentCall(callLogId)
                    if (deleted) {
                        deletedCount++
                    }
                }

                if (deletedCount > 0) {
                    _state.update { current ->
                        val updatedItems = current.items.filterNot { entry -> entry.id in callLogIds.toSet() }
                        current.copy(
                            items = updatedItems,
                            loadedCount = updatedItems.size,
                            message = if (deletedCount > 1) {
                                "Recent group deleted"
                            } else {
                                "Recent entry deleted"
                            }
                        )
                    }
                } else {
                    _state.update { it.copy(message = "Failed to delete recent entries") }
                }
            } catch (_: Exception) {
                _state.update { it.copy(message = "Failed to delete recent entries") }
            }
        }
    }

    private fun load(limit: Int, isLoadMore: Boolean) {
        if (_state.value.isLoading || _state.value.isLoadingMore) return

        viewModelScope.launch {
            if (isLoadMore) {
                _state.update { it.copy(isLoadingMore = true, message = null) }
            } else {
                _state.update { it.copy(isLoading = true, message = null) }
            }

            try {
                val data = getRecentCalls(limit)
                hasLoadedOnce = true
                currentLimit = limit

                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        items = data,
                        loadedCount = data.size,
                        canLoadMore = data.size >= limit
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        message = if (isLoadMore) {
                            "Failed to load more recents"
                        } else {
                            "Failed to load recents"
                        }
                    )
                }
            }
        }
    }
}