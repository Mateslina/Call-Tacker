package cz.cvut.fit.calltracker.features.timetracking.auth.presentation

sealed interface TimesmithAuthError {
    val message: String

    data object EmptyCredentials : TimesmithAuthError {
        override val message: String = "Enter both email and password."
    }

    data object NoInternet : TimesmithAuthError {
        override val message: String = "No internet connection. Check your network and try again."
    }

    data object InvalidCredentials : TimesmithAuthError {
        override val message: String = "Invalid email or password."
    }

    data object ServerUnavailable : TimesmithAuthError {
        override val message: String = "Timesmith is temporarily unavailable. Try again later."
    }

    data class Api(
        override val message: String
    ) : TimesmithAuthError
}

data class TimesmithAuthUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val error: TimesmithAuthError? = null,
    val isPasswordVisible: Boolean = false
)