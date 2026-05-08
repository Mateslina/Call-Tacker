package cz.jagu.calltracker.features.timetracking.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.jagu.calltracker.core.timesmith.domain.TimesmithRepository
import cz.jagu.calltracker.features.timetracking.export.ExportedCallsSyncer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

@HiltViewModel
class TimesmithAuthViewModel @Inject constructor(
    private val repository: TimesmithRepository,
    private val exportedCallsSyncer: ExportedCallsSyncer
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimesmithAuthUiState())
    val uiState: StateFlow<TimesmithAuthUiState> = _uiState.asStateFlow()

    init {
        loadCurrentUserIfPossible()
    }

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(
                email = value,
                error = null
            )
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                error = null
            )
        }
    }

    fun onPasswordVisibilityToggle() {
        _uiState.update {
            it.copy(isPasswordVisible = !it.isPasswordVisible)
        }
    }

    fun login() {
        val state = _uiState.value
        val email = state.email.trim()
        val password = state.password

        if (email.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(error = TimesmithAuthError.EmptyCredentials)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null
                )
            }

            runCatching {
                repository.login(
                    email = email,
                    password = password
                )
                warmUpTimesmithCache(force = true)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        password = "",
                        error = null
                    )
                }

                syncExportedCallsInBackground()
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = false,
                        error = mapLoginError(throwable)
                    )
                }
            }
        }
    }

    fun onLoggedOut() {
        _uiState.update {
            TimesmithAuthUiState(
                email = it.email,
                isPasswordVisible = it.isPasswordVisible,
                isLoggedIn = false,
                isLoading = false,
                password = "",
                error = null
            )
        }
    }

    fun clearError() {
        _uiState.update {
            it.copy(error = null)
        }
    }

    private fun loadCurrentUserIfPossible() {
        if (!repository.isLoggedIn()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null
                )
            }

            runCatching {
                repository.getCurrentUser()
                warmUpTimesmithCache(force = false)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        password = "",
                        error = null
                    )
                }

                syncExportedCallsInBackground()
            }.onFailure { throwable ->
                when (throwable) {
                    is IOException -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoggedIn = true,
                                password = "",
                                error = null
                            )
                        }
                    }

                    is HttpException -> {
                        if (throwable.code() == 401 || throwable.code() == 403) {
                            repository.logout()
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isLoggedIn = false,
                                    password = ""
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isLoggedIn = true,
                                    password = "",
                                    error = null
                                )
                            }
                        }
                    }

                    else -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isLoggedIn = true,
                                password = "",
                                error = null
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun warmUpTimesmithCache(force: Boolean) {
        coroutineScope {
            val projectsJob = async {
                repository.refreshProjects(force = force)
            }

            val tagsJob = async {
                repository.refreshTags(force = force)
            }

            val integrationsJob = async {
                runCatching {
                    repository.refreshIntegrations(force = force)
                }
            }

            projectsJob.await()
            tagsJob.await()
            integrationsJob.await()

            runCatching {
                repository.refreshTrackedTimeEntries(force = force)
            }
        }
    }

    private fun syncExportedCallsInBackground() {
        viewModelScope.launch {
            runCatching {
                exportedCallsSyncer.syncRecentExportedCalls()
            }
        }
    }

    private fun mapLoginError(
        throwable: Throwable
    ): TimesmithAuthError {
        return when (throwable) {
            is IOException -> TimesmithAuthError.NoInternet

            is HttpException -> when (throwable.code()) {
                401 -> TimesmithAuthError.InvalidCredentials
                in 500..599 -> TimesmithAuthError.ServerUnavailable
                else -> TimesmithAuthError.Api(
                    message = "Login failed. Error ${throwable.code()}."
                )
            }

            else -> TimesmithAuthError.Api(
                message = throwable.message ?: "Login failed."
            )
        }
    }
}