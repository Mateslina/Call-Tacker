package cz.cvut.fit.calltracker.features.contacts.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.SearchContacts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val searchContacts: SearchContacts
) : ViewModel() {

    private val _state = MutableStateFlow(ContactsUiState())
    val state: StateFlow<ContactsUiState> = _state

    private val _effects = Channel<ContactsUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onEvent(event: ContactsUiEvent) {
        when (event) {
            ContactsUiEvent.ScreenOpened -> {
                viewModelScope.launch {
                    _effects.send(ContactsUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS))
                }
            }

            is ContactsUiEvent.PermissionResult -> {
                if (!event.granted) {
                    _state.update { it.copy(message = "READ_CONTACTS denied") }
                } else {
                    load(query = _state.value.query)
                }
            }

            is ContactsUiEvent.QueryChanged -> {
                _state.update { it.copy(query = event.value) }
                load(query = event.value)
            }

            ContactsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun load(query: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }
            try {
                val items = searchContacts(query, limit = 50)
                _state.update { it.copy(isLoading = false, items = items) }
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, message = "Failed to load contacts") }
            }
        }
    }
}