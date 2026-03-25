package cz.cvut.fit.calltracker.features.recents.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PlaceCallWithAccount
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PrepareCall
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContactByPhoneNumber
import cz.cvut.fit.calltracker.features.recents.domain.usecase.DeleteRecentCall
import cz.cvut.fit.calltracker.features.recents.domain.usecase.GetRecentCalls
import cz.cvut.fit.calltracker.features.timetracking.export.ExportedCallsStore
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
    private val placeCallWithAccount: PlaceCallWithAccount,
    private val accessManager: AppAccessManager,
    private val exportedCallsStore: ExportedCallsStore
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
                syncAccessFlags()
                refreshExportedFlags()

                val access = accessManager.getState()

                when {
                    !access.isDefaultDialer -> {
                        clearForMissingDefaultDialer()
                    }

                    !access.hasReadCallLog -> {
                        clearForMissingReadCallLogPermission()
                    }

                    else -> {
                        _state.update {
                            it.copy(
                                hasReadCallLogPermission = true,
                                isDefaultDialer = true
                            )
                        }

                        if (!hasLoadedOnce || _state.value.items.isEmpty()) {
                            load(limit = PAGE_SIZE, isLoadMore = false)
                        }
                    }
                }
            }

            is RecentsUiEvent.ReadCallLogPermissionResult -> {
                syncAccessFlags()

                if (!event.granted) {
                    clearForMissingReadCallLogPermission(
                        message = "Call history permission denied"
                    )
                    return
                }

                val access = accessManager.getState()

                if (!access.isDefaultDialer) {
                    clearForMissingDefaultDialer(
                        message = "Set the app as default dialer to use recents"
                    )
                    return
                }

                _state.update {
                    it.copy(
                        hasReadCallLogPermission = true,
                        isDefaultDialer = true
                    )
                }

                load(limit = PAGE_SIZE, isLoadMore = false)
            }

            is RecentsUiEvent.CallClicked -> {
                val number = event.number.trim()
                if (number.isBlank()) return

                pendingCallNumber = number

                if (accessManager.getState().canPlaceCalls) {
                    onEvent(RecentsUiEvent.CallPermissionResult(true))
                } else {
                    requestPermission(AppPermission.CallPhone)
                }
            }

            is RecentsUiEvent.OpenContactDetailRequested -> {
                val number = event.number.trim()
                if (number.isBlank()) {
                    _state.update { it.copy(message = "Phone number not available") }
                    return
                }

                pendingOpenContactNumber = number

                if (accessManager.getState().canOpenContactDetail) {
                    onEvent(RecentsUiEvent.ReadContactsPermissionResult(true))
                } else {
                    requestPermission(AppPermission.ReadContacts)
                }
            }

            is RecentsUiEvent.ExportToTimesmithRequested -> {
                val entries = event.entries
                    .filter { it.id.isNotBlank() }

                if (entries.isEmpty()) {
                    _state.update { it.copy(message = "Recent entry not available") }
                    return
                }

                viewModelScope.launch {
                    _effects.send(RecentsUiEffect.OpenTimesmithExport(entries))
                }
            }

            is RecentsUiEvent.DeleteRecentGroupRequested -> {
                val ids = event.callLogIds
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()

                if (ids.isEmpty()) return

                pendingDeleteCallLogIds = ids

                if (accessManager.getState().canDeleteRecents) {
                    onEvent(RecentsUiEvent.WriteCallLogPermissionResult(true))
                } else {
                    requestPermission(AppPermission.WriteCallLog)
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

            is RecentsUiEvent.ReadContactsPermissionResult -> {
                if (!event.granted) {
                    pendingOpenContactNumber = null
                    _state.update { it.copy(message = "Contacts permission denied") }
                    return
                }

                openResolvedContact()
            }

            is RecentsUiEvent.CallPermissionResult -> {
                if (!event.granted) {
                    pendingCallNumber = null
                    _state.update { it.copy(message = "Call permission denied") }
                    return
                }

                val number = pendingCallNumber
                if (number.isNullOrBlank()) {
                    pendingCallNumber = null
                    return
                }

                when (val prepared = prepareCall(number)) {
                    is PreparedCall.Ready -> {
                        pendingCallNumber = null
                        placeCallWithAccount(number, prepared.accountHandle)
                    }

                    PreparedCall.Emergency -> {
                        pendingCallNumber = null
                        placeCallWithAccount(number, null)
                    }

                    is PreparedCall.NeedsAccountSelection -> {
                        _state.update {
                            it.copy(
                                showSimPicker = true,
                                simOptions = prepared.options
                            )
                        }
                    }
                }
            }

            is RecentsUiEvent.WriteCallLogPermissionResult -> {
                if (!event.granted) {
                    pendingDeleteCallLogIds = emptyList()
                    _state.update { it.copy(message = "Delete recents permission denied") }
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
                            simOptions = emptyList(),
                            message = "Phone number not available"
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

    private fun requestPermission(permission: AppPermission) {
        viewModelScope.launch {
            _effects.send(RecentsUiEffect.RequestPermission(permission))
        }
    }

    private fun syncAccessFlags() {
        val access = accessManager.getState()
        _state.update {
            it.copy(
                hasReadCallLogPermission = access.hasReadCallLog,
                isDefaultDialer = access.isDefaultDialer
            )
        }
    }

    private fun refreshExportedFlags() {
        _state.update {
            it.copy(
                exportedCallLogIds = exportedCallsStore.getExportedCallLogIds()
            )
        }
    }

    private fun clearForMissingDefaultDialer(message: String? = null) {
        hasLoadedOnce = false
        currentLimit = PAGE_SIZE
        _state.update {
            it.copy(
                isLoading = false,
                isLoadingMore = false,
                canLoadMore = false,
                loadedCount = 0,
                isDefaultDialer = false,
                items = emptyList(),
                exportedCallLogIds = exportedCallsStore.getExportedCallLogIds(),
                message = message,
                showSimPicker = false,
                simOptions = emptyList()
            )
        }
    }

    private fun clearForMissingReadCallLogPermission(message: String? = null) {
        hasLoadedOnce = false
        currentLimit = PAGE_SIZE
        _state.update {
            it.copy(
                isLoading = false,
                isLoadingMore = false,
                canLoadMore = false,
                loadedCount = 0,
                hasReadCallLogPermission = false,
                items = emptyList(),
                exportedCallLogIds = exportedCallsStore.getExportedCallLogIds(),
                message = message,
                showSimPicker = false,
                simOptions = emptyList()
            )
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
                    val idSet = callLogIds.toSet()

                    _state.update { current ->
                        val updatedItems = current.items.filterNot { entry -> entry.id in idSet }
                        current.copy(
                            items = updatedItems,
                            loadedCount = updatedItems.size,
                            canLoadMore = updatedItems.size >= currentLimit,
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
                        hasReadCallLogPermission = true,
                        isDefaultDialer = true,
                        isLoading = false,
                        isLoadingMore = false,
                        items = data,
                        loadedCount = data.size,
                        canLoadMore = data.size >= limit,
                        exportedCallLogIds = exportedCallsStore.getExportedCallLogIds()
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