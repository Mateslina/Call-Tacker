package cz.cvut.fit.calltracker.features.contacts.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContacts
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val getContacts: GetContacts
) : ViewModel() {

    private val _state = MutableStateFlow(ContactsUiState())
    val state: StateFlow<ContactsUiState> = _state

    private val _effects = Channel<ContactsUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onEvent(event: ContactsUiEvent) {
        when (event) {
            ContactsUiEvent.ScreenOpened -> {
                viewModelScope.launch {
                    _effects.send(
                        ContactsUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS)
                    )
                }
            }

            is ContactsUiEvent.PermissionResult -> {
                if (!event.granted) {
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = false,
                            isLoading = false,
                            items = emptyList(),
                            message = "Contacts permission denied"
                        )
                    }
                } else {
                    _state.update { it.copy(hasReadContactsPermission = true) }
                    load()
                }
            }

            ContactsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }
            try {
                val items = getContacts(limit = 300)
                _state.update {
                    it.copy(
                        isLoading = false,
                        items = items
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = "Failed to load contacts"
                    )
                }
            }
        }
    }
}