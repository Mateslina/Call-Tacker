package cz.cvut.fit.calltracker.features.contacts.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.InvalidateContactsCache
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.ObserveContactsChanges
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.SearchContacts
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SearchContactsViewModel @Inject constructor(
    private val searchContacts: SearchContacts,
    private val invalidateContactsCache: InvalidateContactsCache,
    observeContactsChanges: ObserveContactsChanges
) : ViewModel() {

    private val _state = MutableStateFlow(SearchContactsUiState())
    val state: StateFlow<SearchContactsUiState> = _state

    private val _effects = Channel<SearchContactsUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var searchJob: Job? = null
    private var hasRequestedPermission = false

    init {
        viewModelScope.launch {
            observeContactsChanges()
                .drop(1)
                .collect {
                    if (_state.value.hasReadContactsPermission && _state.value.query.isNotBlank()) {
                        search(_state.value.query)
                    }
                }
        }
    }

    fun onEvent(event: SearchContactsUiEvent) {
        when (event) {
            SearchContactsUiEvent.ScreenOpened -> {
                if (hasRequestedPermission) return
                hasRequestedPermission = true

                viewModelScope.launch {
                    _effects.send(
                        SearchContactsUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS)
                    )
                }
            }

            is SearchContactsUiEvent.PermissionResult -> {
                if (!event.granted) {
                    searchJob?.cancel()
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = false,
                            isLoading = false,
                            items = emptyList(),
                            message = "Contacts permission denied"
                        )
                    }
                } else {
                    searchJob?.cancel()
                    _state.update {
                        it.copy(
                            hasReadContactsPermission = true,
                            isLoading = false,
                            items = emptyList()
                        )
                    }
                }
            }

            is SearchContactsUiEvent.QueryChanged -> {
                _state.update { it.copy(query = event.value) }

                if (_state.value.hasReadContactsPermission) {
                    search(event.value)
                }
            }

            SearchContactsUiEvent.RefreshRequested -> {
                if (_state.value.hasReadContactsPermission) {
                    viewModelScope.launch {
                        invalidateContactsCache()
                        search(_state.value.query)
                    }
                }
            }

            SearchContactsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun search(query: String) {
        searchJob?.cancel()

        if (query.isBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    items = emptyList(),
                    message = null
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(200)

            _state.update {
                it.copy(
                    isLoading = true,
                    message = null
                )
            }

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
                        items = emptyList(),
                        message = "Failed to search contacts"
                    )
                }
            }
        }
    }
}