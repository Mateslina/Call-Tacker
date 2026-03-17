package cz.cvut.fit.calltracker.features.dialpad.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.calling.domain.model.PreparedCall
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PlaceCallWithAccount
import cz.cvut.fit.calltracker.core.calling.domain.usecase.PrepareCall
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem
import cz.cvut.fit.calltracker.features.contacts.domain.usecase.GetContacts
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.Normalizer
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DialPadViewModel @Inject constructor(
    private val prepareCall: PrepareCall,
    private val placeCallWithAccount: PlaceCallWithAccount,
    private val getContacts: GetContacts,
    private val accessManager: AppAccessManager
) : ViewModel() {

    private val _state = MutableStateFlow(DialPadUiState())
    val state: StateFlow<DialPadUiState> = _state

    private val _effects = Channel<DialPadUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var allContacts: List<ContactItem> = emptyList()
    private var pendingCallNumber: String? = null

    fun onEvent(event: DialPadUiEvent) {
        when (event) {
            DialPadUiEvent.ScreenOpened -> {
                val access = accessManager.getState()
                _state.update { it.copy(hasContactsPermission = access.hasReadContacts) }

                if (access.hasReadContacts) {
                    loadContacts()
                } else {
                    allContacts = emptyList()
                    _state.update { it.copy(suggestions = emptyList()) }
                }
            }

            is DialPadUiEvent.DigitPressed -> {
                _state.update {
                    it.copy(enteredNumber = it.enteredNumber + event.digit)
                }
                refreshSuggestions()
            }

            DialPadUiEvent.BackspacePressed -> {
                _state.update {
                    it.copy(enteredNumber = it.enteredNumber.dropLast(1))
                }
                refreshSuggestions()
            }

            DialPadUiEvent.ClearPressed -> {
                _state.update {
                    it.copy(
                        enteredNumber = "",
                        suggestions = emptyList()
                    )
                }
            }

            DialPadUiEvent.CallClicked -> {
                val number = _state.value.enteredNumber.trim()
                if (number.isBlank()) return

                pendingCallNumber = number

                val access = accessManager.getState()
                if (access.hasCallPhone) {
                    onEvent(DialPadUiEvent.CallPermissionResult(true))
                } else {
                    requestPermission(AppPermission.CallPhone)
                }
            }

            is DialPadUiEvent.ContactSuggestionClicked -> {
                _state.update {
                    it.copy(
                        enteredNumber = event.contact.phoneNumber,
                        suggestions = emptyList()
                    )
                }
            }

            is DialPadUiEvent.SuggestionCallClicked -> {
                pendingCallNumber = event.contact.phoneNumber

                _state.update {
                    it.copy(enteredNumber = event.contact.phoneNumber)
                }

                val access = accessManager.getState()
                if (access.hasCallPhone) {
                    onEvent(DialPadUiEvent.CallPermissionResult(true))
                } else {
                    requestPermission(AppPermission.CallPhone)
                }
            }

            is DialPadUiEvent.ExternalNumberReceived -> {
                val sanitizedNumber = sanitizeExternalNumber(event.number)
                if (sanitizedNumber.isBlank()) return

                _state.update {
                    it.copy(
                        enteredNumber = sanitizedNumber,
                        suggestions = emptyList()
                    )
                }
                refreshSuggestions()

                if (event.shouldAutoPlaceCall) {
                    pendingCallNumber = sanitizedNumber

                    val access = accessManager.getState()
                    if (access.hasCallPhone) {
                        onEvent(DialPadUiEvent.CallPermissionResult(true))
                    } else {
                        requestPermission(AppPermission.CallPhone)
                    }
                }
            }

            is DialPadUiEvent.ContactsPermissionResult -> {
                _state.update { it.copy(hasContactsPermission = event.granted) }

                if (event.granted) {
                    loadContacts()
                } else {
                    allContacts = emptyList()
                    _state.update { it.copy(suggestions = emptyList()) }
                }
            }

            is DialPadUiEvent.CallPermissionResult -> {
                if (!event.granted) {
                    pendingCallNumber = null
                    return
                }

                val number = pendingCallNumber ?: _state.value.enteredNumber
                if (number.isBlank()) {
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

            DialPadUiEvent.SimPickerDismissed -> {
                pendingCallNumber = null
                _state.update {
                    it.copy(
                        showSimPicker = false,
                        simOptions = emptyList()
                    )
                }
            }

            is DialPadUiEvent.SimSelected -> {
                val number = pendingCallNumber ?: _state.value.enteredNumber
                pendingCallNumber = null

                if (number.isBlank()) {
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
        }
    }

    private fun requestPermission(permission: AppPermission) {
        viewModelScope.launch {
            _effects.send(DialPadUiEffect.RequestPermission(permission))
        }
    }

    private fun loadContacts() {
        viewModelScope.launch {
            try {
                allContacts = getContacts(limit = 1000)
                refreshSuggestions()
            } catch (_: Exception) {
                allContacts = emptyList()
                _state.update { it.copy(suggestions = emptyList()) }
            }
        }
    }

    private fun refreshSuggestions() {
        val currentInput = _state.value.enteredNumber
        val normalizedNumberQuery = normalizePhone(currentInput)
        val t9Query = currentInput.filter { it in '2'..'9' }

        if (!_state.value.hasContactsPermission) {
            _state.update { it.copy(suggestions = emptyList()) }
            return
        }

        if (currentInput.isBlank()) {
            _state.update { it.copy(suggestions = emptyList()) }
            return
        }

        val suggestions = allContacts
            .asSequence()
            .mapNotNull { contact ->
                val score = scoreContact(
                    contact = contact,
                    numberQuery = normalizedNumberQuery,
                    t9Query = t9Query
                ) ?: return@mapNotNull null

                ScoredContact(contact, score)
            }
            .sortedWith(
                compareBy<ScoredContact> { it.score }
                    .thenBy { it.contact.displayName.lowercase() }
                    .thenBy { normalizePhone(it.contact.phoneNumber) }
            )
            .map { it.contact }
            .distinctBy { "${it.lookupKey}|${it.phoneNumber}" }
            .take(6)
            .toList()

        _state.update { it.copy(suggestions = suggestions) }
    }

    private fun scoreContact(
        contact: ContactItem,
        numberQuery: String,
        t9Query: String
    ): Int? {
        val normalizedPhone = normalizePhone(contact.phoneNumber)
        val normalizedName = normalizeName(contact.displayName)
        val fullNameDigits = toT9Digits(normalizedName)

        if (numberQuery.isNotBlank()) {
            if (normalizedPhone.startsWith(numberQuery)) return 0
            if (normalizedPhone.contains(numberQuery)) return 1
        }

        if (t9Query.isBlank()) return null

        if (fullNameDigits.startsWith(t9Query)) return 2

        val words = normalizedName
            .split(" ")
            .filter { it.isNotBlank() }

        val wordDigits = words.map { toT9Digits(it) }

        if (wordDigits.any { it.startsWith(t9Query) }) return 3
        if (fullNameDigits.contains(t9Query)) return 4
        if (wordDigits.any { it.contains(t9Query) }) return 5

        return null
    }

    private fun normalizePhone(value: String): String {
        return value.filter { it.isDigit() || it == '+' }
    }

    private fun normalizeName(value: String): String {
        return Normalizer.normalize(value.lowercase().trim(), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .replace("[^a-z0-9 ]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    private fun toT9Digits(value: String): String {
        return value.mapNotNull { char ->
            when (char) {
                in 'a'..'c' -> '2'
                in 'd'..'f' -> '3'
                in 'g'..'i' -> '4'
                in 'j'..'l' -> '5'
                in 'm'..'o' -> '6'
                in 'p'..'s' -> '7'
                in 't'..'v' -> '8'
                in 'w'..'z' -> '9'
                in '0'..'9' -> char
                else -> null
            }
        }.joinToString("")
    }

    private fun sanitizeExternalNumber(number: String): String {
        return number
            .trim()
            .filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    }

    private data class ScoredContact(
        val contact: ContactItem,
        val score: Int
    )
}