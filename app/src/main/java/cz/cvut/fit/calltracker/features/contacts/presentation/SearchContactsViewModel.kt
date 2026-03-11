package cz.cvut.fit.calltracker.features.contacts.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.SearchContacts
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SearchContactsViewModel @Inject constructor(
    private val searchContacts: SearchContacts
) : ViewModel() {

    private val _state = MutableStateFlow(SearchContactsUiState())
    val state: StateFlow<SearchContactsUiState> = _state

    private val _effects = Channel<SearchContactsUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var searchJob: Job? = null

    fun onEvent(event: SearchContactsUiEvent) {
        when (event) {
            SearchContactsUiEvent.ScreenOpened -> {
                viewModelScope.launch {
                    _effects.send(
                        SearchContactsUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS)
                    )
                }
            }

            is SearchContactsUiEvent.PermissionResult -> {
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
                    search(_state.value.query)
                }
            }

            is SearchContactsUiEvent.QueryChanged -> {
                _state.update { it.copy(query = event.value) }
                if (_state.value.hasReadContactsPermission) {
                    search(event.value)
                }
            }

            SearchContactsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun search(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            _state.update { it.copy(isLoading = true, message = null) }
            try {
                val items = searchContacts(query, limit = 300)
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
                        message = "Failed to search contacts"
                    )
                }
            }
        }
    }
}