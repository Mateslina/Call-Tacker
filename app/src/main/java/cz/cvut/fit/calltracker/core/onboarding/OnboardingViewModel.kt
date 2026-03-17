package cz.cvut.fit.calltracker.core.onboarding

import androidx.lifecycle.ViewModel
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.access.AppAccessState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OnboardingUiState(
    val showOnboarding: Boolean = true,
    val access: AppAccessState = AppAccessState()
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val accessManager: AppAccessManager,
    private val onboardingPreferences: OnboardingPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(buildState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun refresh() {
        _state.value = buildState()
    }

    fun completeOnboarding() {
        onboardingPreferences.setCompleted(true)
        _state.value = buildState()
    }

    private fun buildState(): OnboardingUiState {
        return OnboardingUiState(
            showOnboarding = !onboardingPreferences.isCompleted(),
            access = accessManager.getState()
        )
    }
}