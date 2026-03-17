package cz.cvut.fit.calltracker.core.platform.ui

import androidx.lifecycle.ViewModel
import cz.cvut.fit.calltracker.core.access.AppAccessManager
import cz.cvut.fit.calltracker.core.onboarding.OnboardingPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DefaultDialerNoticeUiState(
    val isVisible: Boolean = false
)

@HiltViewModel
class DefaultDialerNoticeViewModel @Inject constructor(
    private val accessManager: AppAccessManager,
    private val onboardingPreferences: OnboardingPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(buildState())
    val state: StateFlow<DefaultDialerNoticeUiState> = _state.asStateFlow()

    fun refresh() {
        _state.value = buildState()
    }

    fun dismissTemporarily() {
        onboardingPreferences.snoozeDefaultDialerNotice()
        _state.value = buildState()
    }

    private fun buildState(): DefaultDialerNoticeUiState {
        val access = accessManager.getState()

        if (access.isDefaultDialer) {
            onboardingPreferences.clearDefaultDialerNoticeSnooze()
        }

        val now = System.currentTimeMillis()
        val snoozedUntil = onboardingPreferences.getDefaultDialerNoticeSnoozedUntilMillis()

        val shouldShow = onboardingPreferences.isCompleted() &&
                !access.isDefaultDialer &&
                now >= snoozedUntil

        return DefaultDialerNoticeUiState(
            isVisible = shouldShow
        )
    }
}