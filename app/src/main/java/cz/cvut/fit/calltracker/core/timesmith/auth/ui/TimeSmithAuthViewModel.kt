package cz.cvut.fit.calltracker.features.timetracking.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.cvut.fit.calltracker.core.timesmith.domain.TimesmithRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TimesmithAuthViewModel @Inject constructor(
    private val repository: TimesmithRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimesmithAuthUiState())
    val uiState: StateFlow<TimesmithAuthUiState> = _uiState.asStateFlow()

    init {
        loadCurrentUserIfPossible()
    }

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(email = value, errorMessage = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(password = value, errorMessage = null)
        }
    }

    fun login() {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Vyplň email i heslo.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null)
            }

            runCatching {
                repository.login(
                    email = state.email.trim(),
                    password = state.password
                )
            }.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        userName = user.name,
                        userEmail = user.email,
                        password = ""
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Přihlášení selhalo."
                    )
                }
            }
        }
    }

    fun refreshUser() {
        loadCurrentUserIfPossible()
    }

    fun logout() {
        repository.logout()
        _uiState.update {
            TimesmithAuthUiState()
        }
    }

    fun clearError() {
        _uiState.update {
            it.copy(errorMessage = null)
        }
    }

    private fun loadCurrentUserIfPossible() {
        if (!repository.isLoggedIn()) {
            _uiState.update {
                it.copy(isLoggedIn = false, userName = null, userEmail = null)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null)
            }

            runCatching {
                repository.getCurrentUser()
            }.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        userName = user.name,
                        userEmail = user.email
                    )
                }
            }.onFailure {
                repository.logout()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = false,
                        userName = null,
                        userEmail = null,
                        password = ""
                    )
                }
            }
        }
    }
}