package cz.cvut.fit.calltracker.features.contacts.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContactByLookupKey
import cz.cvut.fit.calltracker.features.dialpad.domain.usecase.PlaceCall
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
    private val placeCall: PlaceCall
) : ViewModel() {

    private val _state = MutableStateFlow(ContactDetailUiState())
    val state: StateFlow<ContactDetailUiState> = _state

    private val _effects = Channel<ContactDetailUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var currentLookupKey: String = ""

    fun onEvent(event: ContactDetailUiEvent) {
        when (event) {
            is ContactDetailUiEvent.ScreenOpened -> {
                currentLookupKey = event.lookupKey
                viewModelScope.launch {
                    _effects.send(
                        ContactDetailUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS)
                    )
                }
            }

            is ContactDetailUiEvent.ContactsPermissionResult -> {
                if (!event.granted) {
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = false,
                            isLoading = false,
                            contact = null,
                            message = "Contacts permission denied"
                        )
                    }
                } else {
                    _state.update { it.copy(hasReadContactsPermission = true) }
                    load()
                }
            }

            ContactDetailUiEvent.CallClicked -> {
                viewModelScope.launch {
                    _effects.send(
                        ContactDetailUiEffect.RequestPermission(Manifest.permission.CALL_PHONE)
                    )
                }
            }

            is ContactDetailUiEvent.CallPermissionResult -> {
                if (!event.granted) {
                    _state.update { it.copy(message = "Call permission denied") }
                } else {
                    val number = _state.value.contact?.phoneNumber
                    if (!number.isNullOrBlank()) {
                        placeCall(number)
                    }
                }
            }

            ContactDetailUiEvent.RefreshRequested -> {
                if (_state.value.hasReadContactsPermission) {
                    load()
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
}