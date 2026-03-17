package cz.cvut.fit.calltracker.features.contacts.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PlaceCallWithAccount
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PrepareCall
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.DeleteContactByLookupKey
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContactByLookupKey
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.InvalidateContactsCache
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ContactDetailViewModel @Inject constructor(
    private val getContactByLookupKey: GetContactByLookupKey,
    private val deleteContactByLookupKey: DeleteContactByLookupKey,
    private val invalidateContactsCache: InvalidateContactsCache,
    private val prepareCall: PrepareCall,
    private val placeCallWithAccount: PlaceCallWithAccount,
    private val accessManager: AppAccessManager
) : ViewModel() {

    private val _state = MutableStateFlow(ContactDetailUiState())
    val state: StateFlow<ContactDetailUiState> = _state

    private val _effects = Channel<ContactDetailUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var currentLookupKey: String = ""
    private var pendingCallNumber: String? = null

    fun onEvent(event: ContactDetailUiEvent) {
        when (event) {
            is ContactDetailUiEvent.ScreenOpened -> {
                currentLookupKey = event.lookupKey
                val access = accessManager.getState()

                if (access.canOpenContactDetail) {
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = true,
                            showDeletePermissionGate = false
                        )
                    }
                    load()
                } else {
                    viewModelScope.launch {
                        _effects.send(
                            ContactDetailUiEffect.RequestPermission(AppPermission.ReadContacts)
                        )
                    }
                }
            }

            is ContactDetailUiEvent.ContactsPermissionResult -> {
                if (!event.granted) {
                    pendingCallNumber = null
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = false,
                            isLoading = false,
                            contact = null,
                            message = "Contacts permission denied",
                            showDeletePermissionGate = false
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = true,
                            showDeletePermissionGate = false
                        )
                    }
                    load()
                }
            }

            ContactDetailUiEvent.CallClicked -> {
                val number = _state.value.contact?.phoneNumber?.trim()
                if (number.isNullOrBlank()) {
                    _state.update { it.copy(message = "Phone number not available") }
                    return
                }

                pendingCallNumber = number

                val access = accessManager.getState()
                if (access.canPlaceCalls) {
                    onEvent(ContactDetailUiEvent.CallPermissionResult(true))
                } else {
                    viewModelScope.launch {
                        _effects.send(
                            ContactDetailUiEffect.RequestPermission(AppPermission.CallPhone)
                        )
                    }
                }
            }

            is ContactDetailUiEvent.CallPermissionResult -> {
                if (!event.granted) {
                    pendingCallNumber = null
                    _state.update { it.copy(message = "Call permission denied") }
                    return
                }

                val number = pendingCallNumber ?: _state.value.contact?.phoneNumber?.trim()
                if (number.isNullOrBlank()) {
                    pendingCallNumber = null
                    _state.update { it.copy(message = "Phone number not available") }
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

            ContactDetailUiEvent.SimPickerDismissed -> {
                pendingCallNumber = null
                _state.update {
                    it.copy(
                        showSimPicker = false,
                        simOptions = emptyList()
                    )
                }
            }

            is ContactDetailUiEvent.SimSelected -> {
                val number = pendingCallNumber ?: _state.value.contact?.phoneNumber?.trim()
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

            ContactDetailUiEvent.DeleteClicked -> {
                val access = accessManager.getState()

                if (access.canEditContacts) {
                    deleteCurrentContact()
                } else {
                    _state.update {
                        it.copy(
                            showDeletePermissionGate = true,
                            message = null
                        )
                    }
                }
            }

            is ContactDetailUiEvent.WriteContactsPermissionResult -> {
                if (!event.granted) {
                    _state.update {
                        it.copy(
                            showDeletePermissionGate = false,
                            message = "Contacts edit permission denied"
                        )
                    }
                } else {
                    _state.update { it.copy(showDeletePermissionGate = false) }
                    deleteCurrentContact()
                }
            }

            ContactDetailUiEvent.DeletePermissionGateDismissed -> {
                _state.update { it.copy(showDeletePermissionGate = false) }
            }

            ContactDetailUiEvent.RefreshRequested -> {
                val access = accessManager.getState()

                if (access.canOpenContactDetail) {
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = true,
                            showDeletePermissionGate = false
                        )
                    }
                    load()
                } else {
                    pendingCallNumber = null
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = false,
                            isLoading = false,
                            contact = null,
                            showDeletePermissionGate = false
                        )
                    }
                }
            }

            ContactDetailUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }

            try {
                val contact = getContactByLookupKey(currentLookupKey)
                _state.update {
                    it.copy(
                        isLoading = false,
                        contact = contact,
                        message = if (contact == null) "Contact not found" else null
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = "Failed to load contact"
                    )
                }
            }
        }
    }

    private fun deleteCurrentContact() {
        viewModelScope.launch {
            val lookupKey = currentLookupKey
            if (lookupKey.isBlank()) {
                _state.update { it.copy(message = "Contact not found") }
                return@launch
            }

            _state.update {
                it.copy(
                    isLoading = true,
                    message = null,
                    showDeletePermissionGate = false
                )
            }

            try {
                val deleted = deleteContactByLookupKey(lookupKey)

                if (deleted) {
                    invalidateContactsCache()
                    _state.update {
                        it.copy(
                            isLoading = false,
                            contact = null
                        )
                    }
                    _effects.send(ContactDetailUiEffect.NavigateBackAfterDelete)
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            message = "Failed to delete contact"
                        )
                    }
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = "Failed to delete contact"
                    )
                }
            }
        }
    }
}