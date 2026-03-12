package cz.cvut.fit.calltracker.features.contacts.presentation

import android.Manifest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContacts
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.InvalidateContactsCache
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.ObserveContactsChanges
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.ObserveFavoriteLookupKeys
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.ToggleFavoriteContact
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val getContacts: GetContacts,
    private val invalidateContactsCache: InvalidateContactsCache,
    observeFavoriteLookupKeys: ObserveFavoriteLookupKeys,
    observeContactsChanges: ObserveContactsChanges,
    private val toggleFavoriteContact: ToggleFavoriteContact
) : ViewModel() {

    private val _state = MutableStateFlow(ContactsUiState())
    val state: StateFlow<ContactsUiState> = _state

    private val _effects = Channel<ContactsUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var allContacts: List<ContactItem> = emptyList()
    private var favoriteLookupKeys: Set<String> = emptySet()
    private var hasRequestedPermission = false

    init {
        viewModelScope.launch {
            observeFavoriteLookupKeys().collect { favorites ->
                favoriteLookupKeys = favorites
                publishItems()
            }
        }

        viewModelScope.launch {
            observeContactsChanges()
                .drop(1)
                .collect {
                    if (_state.value.hasReadContactsPermission) {
                        load(forceRefresh = false)
                    }
                }
        }
    }

    fun onEvent(event: ContactsUiEvent) {
        when (event) {
            ContactsUiEvent.ScreenOpened -> {
                if (hasRequestedPermission) return
                hasRequestedPermission = true

                viewModelScope.launch {
                    _effects.send(
                        ContactsUiEffect.RequestPermission(Manifest.permission.READ_CONTACTS)
                    )
                }
            }

            is ContactsUiEvent.PermissionResult -> {
                if (!event.granted) {
                    allContacts = emptyList()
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
                    load(forceRefresh = true)
                }
            }

            ContactsUiEvent.RefreshRequested -> {
                if (_state.value.hasReadContactsPermission) {
                    load(forceRefresh = true)
                }
            }

            is ContactsUiEvent.FavoriteClicked -> {
                viewModelScope.launch {
                    toggleFavoriteContact(event.lookupKey)
                }
            }

            ContactsUiEvent.MessageShown -> {
                _state.update { it.copy(message = null) }
            }
        }
    }

    private fun load(forceRefresh: Boolean) {
        if (_state.value.isLoading) return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }

            try {
                if (forceRefresh) {
                    invalidateContactsCache()
                }

                allContacts = getContacts(limit = 300)
                    .sortedWith(
                        compareBy<ContactItem> { normalizeForSort(it.displayName) }
                            .thenBy { normalizePhone(it.phoneNumber) }
                    )

                _state.update { it.copy(isLoading = false) }
                publishItems()
            } catch (_: Exception) {
                allContacts = emptyList()
                _state.update {
                    it.copy(
                        isLoading = false,
                        items = emptyList(),
                        message = "Failed to load contacts"
                    )
                }
            }
        }
    }

    private fun publishItems() {
        val mapped = allContacts.map { contact ->
            contact.copy(isFavorite = contact.lookupKey in favoriteLookupKeys)
        }

        _state.update { it.copy(items = mapped) }
    }

    private fun normalizeForSort(value: String): String {
        return value.trim().lowercase()
    }

    private fun normalizePhone(value: String): String {
        return value.filter { it.isDigit() }
    }
}