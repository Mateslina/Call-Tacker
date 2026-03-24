package cz.cvut.fit.calltracker.features.timetracking.auth.ui

data class TimesmithAuthUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val userName: String? = null,
    val userEmail: String? = null,
    val errorMessage: String? = null
)